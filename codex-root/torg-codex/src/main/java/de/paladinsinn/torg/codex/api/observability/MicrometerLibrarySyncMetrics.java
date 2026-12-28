/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncMetrics;
import de.paladinsinn.security.LibrarySyncRunChanged;
import de.paladinsinn.security.SyncStatus;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Micrometer meters of the distributed library sync (observability concept, ADR-023):
 * {@code torg.codex.library.sync.active} (workers on this replica), {@code torg.codex.library.sync.ended{reason}} and
 * {@code torg.codex.library.sync.restarted}. A stale run is counted by the replica whose watchdog announced it.
 */
public class MicrometerLibrarySyncMetrics implements LibrarySyncMetrics {

    /** Gauge of the workers running on this replica. */
    public static final String ACTIVE = "torg.codex.library.sync.active";
    /** Counter of finished runs, tagged by reason. */
    public static final String ENDED_METER = "torg.codex.library.sync.ended";
    /** Counter of restarted runs. */
    public static final String RESTARTED_METER = "torg.codex.library.sync.restarted";

    private static final List<String> REASONS =
            List.of(SUCCESS, INCOMPLETE, FAILED, REAUTH_REQUIRED, REJECTED, CANCELLED, STALE);

    private final AtomicInteger activeWorkers = new AtomicInteger();
    private final Map<String, Counter> ended;
    private final Counter restarted;
    private final String replicaId;

    /**
     * Registers the meters.
     *
     * @param registry  meter registry
     * @param replicaId id of this replica, to count only the stale runs its own watchdog announced
     */
    // Explicit constructor: registers the meters while it is built and checks the arguments, which Lombok cannot express.
    public MicrometerLibrarySyncMetrics(final MeterRegistry registry, final String replicaId) {
        Objects.requireNonNull(registry, "registry");
        this.replicaId = Objects.requireNonNull(replicaId, "replicaId");
        Gauge.builder(ACTIVE, activeWorkers, AtomicInteger::get)
                .description("Library syncs whose worker runs on this replica")
                .register(registry);
        this.ended = REASONS.stream().collect(Collectors.toUnmodifiableMap(Function.identity(),
                reason -> Counter.builder(ENDED_METER)
                        .description("Finished library sync runs")
                        .tag("reason", reason)
                        .register(registry)));
        this.restarted = Counter.builder(RESTARTED_METER)
                .description("Library sync runs restarted after they went silent")
                .register(registry);
    }

    @Override
    public void workerStarted() {
        activeWorkers.incrementAndGet();
    }

    @Override
    public void workerStopped() {
        activeWorkers.decrementAndGet();
    }

    @Override
    public void ended(final String reason) {
        Counter counter = ended.get(reason);
        if (counter == null) {
            throw new IllegalArgumentException("Unknown library sync end reason: " + reason);
        }
        counter.increment();
    }

    @Override
    public void restarted() {
        restarted.increment();
    }

    /**
     * Counts a run as stale when this replica's watchdog announcement ended a running epoch here, and as cancelled
     * when it ended a cancel request no worker confirmed.
     *
     * @param change change of a run on this replica
     */
    @EventListener
    public void onRunChanged(final LibrarySyncRunChanged change) {
        if (!(change.cause() instanceof LibrarySyncInterrupted interrupted)
                || !replicaId.equals(interrupted.detectedBy())) {
            return;
        }
        if (change.previousStatus() == SyncStatus.RUNNING && change.run().status() == SyncStatus.INTERRUPTED) {
            ended(STALE);
        } else if (change.previousStatus() == SyncStatus.CANCEL_REQUESTED
                && change.run().status() == SyncStatus.CANCELLED) {
            // The worker died before it confirmed the cancel request; this replica's watchdog ended the run.
            ended(CANCELLED);
        }
    }
}
