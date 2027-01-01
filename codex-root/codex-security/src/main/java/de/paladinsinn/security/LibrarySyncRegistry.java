/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.event.EventListener;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * This replica's copy of all library sync runs, fed by the cluster events (ADR-023).
 *
 * <p>Every replica applies the same events in the same order (one broker stream, or in-process delivery), so all
 * copies converge. The rules:</p>
 * <ul>
 *   <li>A higher epoch supersedes: a restart claims the run with a newer epoch, and the old worker stops when it sees
 *       it. On the same epoch the smaller replica id wins. Terminal runs are never restarted.</li>
 *   <li>Codex ids are united over heartbeats and restarts, so a reader never loses a publication while a run
 *       restarts; a cancelled run has none.</li>
 *   <li>A cancel request beats a running heartbeat; the worker confirms with {@link SyncStatus#CANCELLED}.</li>
 *   <li>An interruption applies only to the epoch that went silent.</li>
 * </ul>
 * <p>Staleness uses the time this replica received an event, so clock differences between replicas do not matter.
 * Runs expire {@code registry-ttl} after their last event. After every change the registry raises a
 * {@link LibrarySyncRunChanged} for the consumers on this replica.</p>
 */
public class LibrarySyncRegistry {

    /**
     * Result of applying an event to this replica's copy.
     */
    public enum Outcome {
        /** The run changed. */
        CHANGED,
        /** The event was valid but changed nothing (duplicate, late heartbeat of a finished run). */
        UNCHANGED,
        /** The event lost: older epoch, losing replica, other API key, or restart of a finished run. */
        REJECTED
    }

    private final Cache<UUID, LibrarySyncRun> runs;
    private final Clock clock;
    private final Instant createdAt;
    private final Consumer<LibrarySyncRunChanged> changeListener;

    /**
     * Creates an empty registry without change listener.
     *
     * <p>Explicit constructor: it supplies a no-op change listener, which Lombok cannot express.
     *
     * @param ttl   time a run is kept after its last event
     * @param clock clock for receipt times and expiry
     */
    public LibrarySyncRegistry(final Duration ttl, final Clock clock) {
        this(ttl, clock, change -> { });
    }

    /**
     * Creates an empty registry.
     *
     * <p>Explicit constructor: it builds the run cache from the time to live and the clock.
     *
     * @param ttl            time a run is kept after its last event
     * @param clock          clock for receipt times and expiry
     * @param changeListener receives every change after it was applied (outside the registry's locks)
     */
    public LibrarySyncRegistry(final Duration ttl, final Clock clock,
                               final Consumer<LibrarySyncRunChanged> changeListener) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.changeListener = Objects.requireNonNull(changeListener, "changeListener");
        this.runs = Caffeine.newBuilder()
                .expireAfterWrite(Objects.requireNonNull(ttl, "ttl"))
                .ticker(() -> TimeUnit.MILLISECONDS.toNanos(clock.millis()))
                .build();
        this.createdAt = clock.instant();
    }

    /**
     * Applies a heartbeat or status change reported by a worker.
     *
     * @param state reported state
     * @return outcome for this replica
     */
    @EventListener
    public Outcome apply(final LibrarySyncState state) {
        Instant now = clock.instant();
        AtomicReference<Outcome> outcome = new AtomicReference<>(Outcome.UNCHANGED);
        AtomicReference<SyncStatus> previous = new AtomicReference<>();
        LibrarySyncRun result = runs.asMap().compute(state.runId(), (id, current) -> {
            previous.set(current == null ? null : current.status());
            if (current == null) {
                outcome.set(Outcome.CHANGED);
                return newRun(state, now);
            }
            if (!current.fingerprint().equals(state.fingerprint()) || state.epoch() < current.epoch()) {
                outcome.set(Outcome.REJECTED);
                return current;
            }
            boolean newerEpoch = state.epoch() > current.epoch();
            boolean otherOwner = !state.owner().equals(current.owner());
            if (newerEpoch || otherOwner) {
                if (current.status().isTerminal()
                        || (!newerEpoch && !current.owner().isEmpty() && state.owner().compareTo(current.owner()) > 0)) {
                    outcome.set(Outcome.REJECTED);
                    return current;
                }
                outcome.set(Outcome.CHANGED);
                return takeOver(current, state, now);
            }
            if (current.status().isTerminal()) {
                return current;
            }
            LibrarySyncRun next = merge(current, state, now);
            if (next.revision() != current.revision()) {
                outcome.set(Outcome.CHANGED);
            }
            return next;
        });
        return notifyIfChanged(outcome.get(), result, previous.get(), state);
    }

    /**
     * Applies a cancel request: a running run waits for the worker's confirmation, an interrupted one ends at once.
     *
     * @param request cancel request
     * @return outcome for this replica
     */
    @EventListener
    public Outcome apply(final LibrarySyncCancelRequested request) {
        Instant now = clock.instant();
        AtomicReference<Outcome> outcome = new AtomicReference<>(Outcome.UNCHANGED);
        AtomicReference<SyncStatus> previous = new AtomicReference<>();
        LibrarySyncRun result = runs.asMap().compute(request.runId(), (id, current) -> {
            previous.set(current == null ? null : current.status());
            if (current == null) {
                outcome.set(Outcome.CHANGED);
                return new LibrarySyncRun(request.runId(), request.fingerprint(), null, "", 0L,
                        SyncStatus.CANCEL_REQUESTED, List.of(), null, now, 1L);
            }
            if (!current.fingerprint().equals(request.fingerprint())) {
                outcome.set(Outcome.REJECTED);
                return current;
            }
            SyncStatus next = switch (current.status()) {
                case RUNNING -> SyncStatus.CANCEL_REQUESTED;
                case INTERRUPTED -> SyncStatus.CANCELLED;
                default -> null;
            };
            if (next == null) {
                return current;
            }
            outcome.set(Outcome.CHANGED);
            return withStatus(current, next, List.of(), now);
        });
        return notifyIfChanged(outcome.get(), result, previous.get(), request);
    }

    /**
     * Applies a watchdog's finding that the given epoch of a run went silent.
     *
     * @param interrupted watchdog finding
     * @return {@link Outcome#CHANGED} when this event ended the epoch here
     */
    @EventListener
    public Outcome apply(final LibrarySyncInterrupted interrupted) {
        AtomicReference<Outcome> outcome = new AtomicReference<>(Outcome.UNCHANGED);
        AtomicReference<SyncStatus> previous = new AtomicReference<>();
        LibrarySyncRun result = runs.asMap().computeIfPresent(interrupted.runId(), (id, current) -> {
            previous.set(current.status());
            if (current.epoch() != interrupted.epoch()) {
                return current;
            }
            if (current.status() == SyncStatus.RUNNING) {
                outcome.set(Outcome.CHANGED);
                return withStatus(current, SyncStatus.INTERRUPTED, current.ownedCodexIds(), current.lastSeen());
            }
            if (current.status() == SyncStatus.CANCEL_REQUESTED) {
                outcome.set(Outcome.CHANGED);
                return withStatus(current, SyncStatus.CANCELLED, List.of(), current.lastSeen());
            }
            return current;
        });
        return notifyIfChanged(outcome.get(), result, previous.get(), interrupted);
    }

    /**
     * Returns this replica's copy of a run.
     *
     * @param runId sync run id
     * @return the run, or empty when unknown or expired
     */
    public Optional<LibrarySyncRun> find(final UUID runId) {
        return runId == null ? Optional.empty() : Optional.ofNullable(runs.getIfPresent(runId));
    }

    /**
     * Returns the runs that wait for a heartbeat or a cancel confirmation longer than the timeout.
     *
     * @param staleTimeout silence after which a run counts as interrupted
     * @return stale runs
     */
    public List<LibrarySyncRun> stale(final Duration staleTimeout) {
        Instant limit = clock.instant().minus(staleTimeout);
        return runs.asMap().values().stream()
                .filter(run -> run.status() == SyncStatus.RUNNING || run.status() == SyncStatus.CANCEL_REQUESTED)
                .filter(run -> run.lastSeen().isBefore(limit))
                .toList();
    }

    /**
     * Tells whether this replica has listened long enough to treat a missing run as dead: a live run would have
     * sent a heartbeat within the stale timeout.
     *
     * @param staleTimeout silence after which a run counts as interrupted
     * @return {@code true} once the registry is older than the stale timeout
     */
    public boolean isWarm(final Duration staleTimeout) {
        return !clock.instant().isBefore(createdAt.plus(staleTimeout));
    }

    /**
     * Counts the runs this replica knows.
     *
     * @return number of runs
     */
    public long size() {
        runs.cleanUp();
        return runs.estimatedSize();
    }

    private Outcome notifyIfChanged(final Outcome outcome, final LibrarySyncRun run, final SyncStatus previous,
                                    final Object cause) {
        if (outcome == Outcome.CHANGED) {
            changeListener.accept(new LibrarySyncRunChanged(run, previous, cause));
        }
        return outcome;
    }

    private static LibrarySyncRun newRun(final LibrarySyncState state, final Instant now) {
        List<String> ids = state.status() == SyncStatus.CANCELLED ? List.of() : state.ownedCodexIds();
        return new LibrarySyncRun(state.runId(), state.fingerprint(), state.channelId(), state.owner(), state.epoch(),
                state.status(), ids, state.customerId(), now, 1L, state.profileId());
    }

    private static LibrarySyncRun takeOver(final LibrarySyncRun current, final LibrarySyncState state,
                                           final Instant now) {
        SyncStatus status = statusAfter(current, state);
        return new LibrarySyncRun(current.runId(), current.fingerprint(),
                state.channelId() != null ? state.channelId() : current.channelId(),
                state.owner(), state.epoch(), status, idsAfter(status, current, state),
                state.customerId() != null ? state.customerId() : current.customerId(), now,
                current.revision() + 1, profileOf(current, state));
    }

    private static LibrarySyncRun merge(final LibrarySyncRun current, final LibrarySyncState state,
                                        final Instant now) {
        SyncStatus status = statusAfter(current, state);
        List<String> ids = idsAfter(status, current, state);
        String customerId = state.customerId() != null ? state.customerId() : current.customerId();
        boolean changed = status != current.status() || !ids.equals(current.ownedCodexIds())
                || !Objects.equals(customerId, current.customerId());
        return new LibrarySyncRun(current.runId(), current.fingerprint(),
                state.channelId() != null ? state.channelId() : current.channelId(), current.owner(),
                current.epoch(), status, ids, customerId, now, changed ? current.revision() + 1 : current.revision(),
                profileOf(current, state));
    }

    /** A state of an older release names no profile; the run keeps the profile that this replica knows. */
    private static UUID profileOf(final LibrarySyncRun current, final LibrarySyncState state) {
        return state.profileId() != null ? state.profileId() : current.profileId();
    }

    /** A pending cancel request beats a running heartbeat; the worker has to confirm it. */
    private static SyncStatus statusAfter(final LibrarySyncRun current, final LibrarySyncState state) {
        return current.status() == SyncStatus.CANCEL_REQUESTED && state.status() == SyncStatus.RUNNING
                ? SyncStatus.CANCEL_REQUESTED
                : state.status();
    }

    /** Cancelled runs own nothing; every other run keeps the union of all codex ids found. */
    private static List<String> idsAfter(final SyncStatus status, final LibrarySyncRun current,
                                         final LibrarySyncState state) {
        return status == SyncStatus.CANCELLED || status == SyncStatus.CANCEL_REQUESTED
                ? List.of()
                : union(current.ownedCodexIds(), state.ownedCodexIds());
    }

    private static LibrarySyncRun withStatus(final LibrarySyncRun current, final SyncStatus status,
                                             final List<String> ids, final Instant lastSeen) {
        return new LibrarySyncRun(current.runId(), current.fingerprint(), current.channelId(), current.owner(),
                current.epoch(), status, ids, current.customerId(), lastSeen, current.revision() + 1,
                current.profileId());
    }

    private static List<String> union(final List<String> first, final List<String> second) {
        LinkedHashSet<String> ids = new LinkedHashSet<>(first);
        ids.addAll(second);
        return List.copyOf(ids);
    }
}
