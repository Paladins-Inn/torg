/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncRegistry.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Replication rules of the library sync registry (ADR-023): epochs, owners, codex id union,
 * cancellation, interruption, staleness and expiry.
 */
class LibrarySyncRegistryTest {

    private static final ApiKeyFingerprint KEY = ApiKeyFingerprint.of("reader-key");
    private static final ApiKeyFingerprint OTHER_KEY = ApiKeyFingerprint.of("other-key");
    private static final Duration TTL = Duration.ofHours(2);
    private static final Duration STALE = Duration.ofSeconds(30);

    private MutableClock clock;
    private LibrarySyncRegistry registry;
    private UUID runId;
    private final List<LibrarySyncRunChanged> changes = new ArrayList<>();

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-15T10:00:00Z"));
        registry = new LibrarySyncRegistry(TTL, clock, changes::add);
        runId = UUID.randomUUID();
    }

    @Test
    void everyChangeIsSignalledWithThePreviousStatusAndItsCause() {
        LibrarySyncState first = state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null);
        registry.apply(first);
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        LibrarySyncCancelRequested cancel = cancel(KEY);
        registry.apply(cancel);
        LibrarySyncInterrupted silent = new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant());
        registry.apply(silent);
        registry.apply(silent);

        assertThat(changes).hasSize(3);
        assertThat(changes.get(0).previousStatus()).isNull();
        assertThat(changes.get(0).statusChanged()).isTrue();
        assertThat(changes.get(0).cause()).isSameAs(first);
        assertThat(changes.get(1).previousStatus()).isEqualTo(SyncStatus.RUNNING);
        assertThat(changes.get(1).run().status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(changes.get(1).cause()).isSameAs(cancel);
        assertThat(changes.get(2).previousStatus()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(changes.get(2).run().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(changes.get(2).cause()).isSameAs(silent);
    }

    @Test
    void theRunKeepsItsProfileWhenAStateOfAnOlderReleaseNamesNone() {
        UUID profile = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        registry.apply(withProfile(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null), profile));
        assertThat(registry.find(runId).orElseThrow().profileId()).isEqualTo(profile);

        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"), null));
        assertThat(registry.find(runId).orElseThrow().profileId()).as("merge").isEqualTo(profile);

        registry.apply(state("pod-b", 101L, SyncStatus.RUNNING, List.of(), null));
        assertThat(registry.find(runId).orElseThrow().profileId()).as("take over").isEqualTo(profile);

        registry.apply(new LibrarySyncInterrupted(runId, 101L, "pod-c", clock.instant()));
        assertThat(registry.find(runId).orElseThrow().profileId()).as("interrupted").isEqualTo(profile);

        registry.apply(withProfile(state("pod-c", 102L, SyncStatus.RUNNING, List.of(), null), other));
        assertThat(registry.find(runId).orElseThrow().profileId()).as("a named profile wins").isEqualTo(other);
        assertThat(state("pod-a", 1L, SyncStatus.RUNNING, List.of(), null).profileId()).isNull();
    }

    private static LibrarySyncState withProfile(final LibrarySyncState state, final UUID profile) {
        return new LibrarySyncState(state.runId(), state.fingerprint(), state.channelId(), state.owner(), state.epoch(),
                state.status(), state.ownedCodexIds(), state.customerId(), state.sentAt(), profile);
    }

    @Test
    void aChangeOfCodexIdsAloneKeepsTheStatus() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"), null));

        assertThat(changes).hasSize(2);
        assertThat(changes.get(1).statusChanged()).isFalse();
        assertThat(changes.get(1).run().ownedCodexIds()).containsExactly("core", "aysle");
    }

    @Test
    void theDefaultRegistryHasNoListenerAndTheSignalRequiresItsValues() {
        LibrarySyncRegistry silentRegistry = new LibrarySyncRegistry(TTL, clock);
        assertThat(silentRegistry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of(), null)))
                .isEqualTo(Outcome.CHANGED);
        assertThatThrownBy(() -> new LibrarySyncRegistry(TTL, clock, null)).hasMessage("changeListener");
        LibrarySyncRun run = silentRegistry.find(runId).orElseThrow();
        assertThatThrownBy(() -> new LibrarySyncRunChanged(null, null, "cause")).hasMessage("run");
        assertThatThrownBy(() -> new LibrarySyncRunChanged(run, null, null)).hasMessage("cause");
    }

    @Test
    void firstStateCreatesTheRun() {
        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null)))
                .isEqualTo(Outcome.CHANGED);

        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.owner()).isEqualTo("pod-a");
        assertThat(run.epoch()).isEqualTo(100L);
        assertThat(run.status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(run.ownedCodexIds()).containsExactly("core");
        assertThat(run.channelId()).isEqualTo("channel");
        assertThat(run.lastSeen()).isEqualTo(clock.instant());
        assertThat(run.revision()).isEqualTo(1L);
        assertThat(registry.size()).isEqualTo(1L);
    }

    @Test
    void aCancelledFirstStateOwnsNothing() {
        registry.apply(state("pod-a", 100L, SyncStatus.CANCELLED, List.of("core"), null));

        assertThat(registry.find(runId).orElseThrow().ownedCodexIds()).isEmpty();
    }

    @Test
    void heartbeatWithoutChannelKeepsTheKnownChannel() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));

        registry.apply(new LibrarySyncState(runId, KEY, null, "pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"),
                null, clock.instant()));

        assertThat(registry.find(runId).orElseThrow().channelId()).isEqualTo("channel");
        assertThat(registry.find(runId).orElseThrow().ownedCodexIds()).containsExactly("core", "aysle");
    }

    @Test
    void aCustomerIdAloneIsAChange() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));

        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), "4711")))
                .isEqualTo(Outcome.CHANGED);

        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.customerId()).isEqualTo("4711");
        assertThat(run.revision()).isEqualTo(2L);
    }

    @Test
    void heartbeatsUniteCodexIdsAndRaiseTheRevisionOnlyOnChange() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        clock.advance(Duration.ofSeconds(10));

        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"), "4711")))
                .isEqualTo(Outcome.CHANGED);
        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.ownedCodexIds()).containsExactly("core", "aysle");
        assertThat(run.customerId()).isEqualTo("4711");
        assertThat(run.revision()).isEqualTo(2L);

        clock.advance(Duration.ofSeconds(10));
        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"), null)))
                .isEqualTo(Outcome.UNCHANGED);
        run = registry.find(runId).orElseThrow();
        assertThat(run.revision()).isEqualTo(2L);
        assertThat(run.customerId()).as("a missing customer id keeps the known one").isEqualTo("4711");
        assertThat(run.lastSeen()).as("a heartbeat refreshes the receipt time").isEqualTo(clock.instant());
    }

    @Test
    void aChannelIdIsKeptWhenALaterStateLacksIt() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of(), null));
        registry.apply(new LibrarySyncState(runId, KEY, null, "pod-a", 100L, SyncStatus.COMPLETED, List.of("core"),
                null, clock.instant()));

        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.channelId()).isEqualTo("channel");
        assertThat(run.status()).isEqualTo(SyncStatus.COMPLETED);
    }

    @Test
    void statesOfAnotherKeyOrAnOlderEpochAreRejected() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));

        assertThat(registry.apply(new LibrarySyncState(runId, OTHER_KEY, "channel", "pod-a", 100L,
                SyncStatus.RUNNING, List.of("aysle"), null, clock.instant()))).isEqualTo(Outcome.REJECTED);
        assertThat(registry.apply(state("pod-b", 99L, SyncStatus.RUNNING, List.of("aysle"), null)))
                .isEqualTo(Outcome.REJECTED);
        assertThat(registry.find(runId).orElseThrow().ownedCodexIds()).containsExactly("core");
    }

    @Test
    void aNewerEpochTakesTheRunOverAndKeepsTheCodexIdsFound() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), "4711"));
        registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant()));

        assertThat(registry.apply(new LibrarySyncState(runId, KEY, null, "pod-b", 200L, SyncStatus.RUNNING,
                List.of("aysle"), null, clock.instant()))).isEqualTo(Outcome.CHANGED);

        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.owner()).isEqualTo("pod-b");
        assertThat(run.epoch()).isEqualTo(200L);
        assertThat(run.status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(run.ownedCodexIds()).containsExactly("core", "aysle");
        assertThat(run.customerId()).isEqualTo("4711");
        assertThat(run.channelId()).isEqualTo("channel");
    }

    @Test
    void aTakeOverCarriesTheNewChannelAndCustomerIds() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of(), null));

        registry.apply(new LibrarySyncState(runId, KEY, "channel-2", "pod-b", 200L, SyncStatus.RUNNING, List.of(),
                "4711", clock.instant()));

        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.channelId()).isEqualTo("channel-2");
        assertThat(run.customerId()).isEqualTo("4711");
    }

    @Test
    void finishedRunsAreNeverRestarted() {
        registry.apply(state("pod-a", 100L, SyncStatus.COMPLETED, List.of("core"), null));

        assertThat(registry.apply(state("pod-b", 200L, SyncStatus.RUNNING, List.of(), null)))
                .isEqualTo(Outcome.REJECTED);
        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"), null)))
                .as("a late heartbeat of a finished run changes nothing").isEqualTo(Outcome.UNCHANGED);
        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.COMPLETED);
    }

    @Test
    void onTheSameEpochTheSmallerReplicaIdWins() {
        registry.apply(state("pod-b", 200L, SyncStatus.RUNNING, List.of(), null));

        assertThat(registry.apply(state("pod-c", 200L, SyncStatus.RUNNING, List.of(), null)))
                .isEqualTo(Outcome.REJECTED);
        assertThat(registry.apply(state("pod-a", 200L, SyncStatus.RUNNING, List.of(), null)))
                .isEqualTo(Outcome.CHANGED);
        assertThat(registry.find(runId).orElseThrow().owner()).isEqualTo("pod-a");
    }

    @Test
    void aCancelRequestBeatsRunningHeartbeatsUntilTheWorkerConfirms() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));

        assertThat(registry.apply(cancel(KEY))).isEqualTo(Outcome.CHANGED);
        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(registry.find(runId).orElseThrow().ownedCodexIds()).isEmpty();

        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("aysle"), null));
        LibrarySyncRun pending = registry.find(runId).orElseThrow();
        assertThat(pending.status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(pending.ownedCodexIds()).isEmpty();

        registry.apply(state("pod-a", 100L, SyncStatus.CANCELLED, List.of("aysle"), null));
        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(registry.find(runId).orElseThrow().ownedCodexIds()).isEmpty();
    }

    @Test
    void aCancelRequestForAnUnknownRunIsRememberedAgainstLateHeartbeats() {
        assertThat(registry.apply(cancel(KEY))).isEqualTo(Outcome.CHANGED);
        LibrarySyncRun remembered = registry.find(runId).orElseThrow();
        assertThat(remembered.status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(remembered.owner()).isEmpty();

        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null)))
                .isEqualTo(Outcome.CHANGED);
        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(run.ownedCodexIds()).isEmpty();
        assertThat(run.owner()).isEqualTo("pod-a");
    }

    @Test
    void aWorkerOfTheSameEpochReplacesTheUnknownOwnerOfARememberedCancellation() {
        registry.apply(cancel(KEY));

        assertThat(registry.apply(state("pod-z", 0L, SyncStatus.RUNNING, List.of(), null)))
                .isEqualTo(Outcome.CHANGED);
        assertThat(registry.find(runId).orElseThrow().owner()).isEqualTo("pod-z");
    }

    @Test
    void cancelRequestsOfAnotherKeyOrForFinishedRunsChangeNothing() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        assertThat(registry.apply(cancel(OTHER_KEY))).isEqualTo(Outcome.REJECTED);

        registry.apply(state("pod-a", 100L, SyncStatus.COMPLETED, List.of("core"), null));
        assertThat(registry.apply(cancel(KEY))).isEqualTo(Outcome.UNCHANGED);
        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.COMPLETED);
    }

    @Test
    void cancellingAnInterruptedRunEndsItAtOnce() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant()));

        registry.apply(cancel(KEY));

        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.CANCELLED);
    }

    @Test
    void anInterruptionEndsOnlyTheSilentEpoch() {
        assertThat(registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant())))
                .as("unknown run").isEqualTo(Outcome.UNCHANGED);

        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        assertThat(registry.apply(new LibrarySyncInterrupted(runId, 99L, "pod-b", clock.instant())))
                .as("other epoch").isEqualTo(Outcome.UNCHANGED);

        assertThat(registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant())))
                .isEqualTo(Outcome.CHANGED);
        LibrarySyncRun run = registry.find(runId).orElseThrow();
        assertThat(run.status()).isEqualTo(SyncStatus.INTERRUPTED);
        assertThat(run.ownedCodexIds()).containsExactly("core");

        assertThat(registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-c", clock.instant())))
                .as("already interrupted").isEqualTo(Outcome.UNCHANGED);
    }

    @Test
    void anUnconfirmedCancellationEndsAsCancelledWhenTheWorkerIsSilent() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        registry.apply(cancel(KEY));

        assertThat(registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant())))
                .isEqualTo(Outcome.CHANGED);
        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.CANCELLED);
    }

    @Test
    void aLateHeartbeatOfAnInterruptedWorkerResumesTheRun() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null));
        registry.apply(new LibrarySyncInterrupted(runId, 100L, "pod-b", clock.instant()));

        assertThat(registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of("core"), null)))
                .isEqualTo(Outcome.CHANGED);
        assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.RUNNING);
    }

    @Test
    void staleListsSilentRunningAndCancellingRunsOnly() {
        UUID running = runId;
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of(), null));
        runId = UUID.randomUUID();
        UUID cancelling = runId;
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of(), null));
        registry.apply(cancel(KEY));
        runId = UUID.randomUUID();
        registry.apply(state("pod-a", 100L, SyncStatus.COMPLETED, List.of(), null));

        assertThat(registry.stale(STALE)).isEmpty();
        clock.advance(STALE.plusSeconds(1));

        assertThat(registry.stale(STALE)).extracting(LibrarySyncRun::runId)
                .containsExactlyInAnyOrder(running, cancelling);
    }

    @Test
    void theRegistryIsWarmOnceItListenedForTheStaleTimeout() {
        assertThat(registry.isWarm(STALE)).isFalse();
        clock.advance(STALE);
        assertThat(registry.isWarm(STALE)).isTrue();
    }

    @Test
    void runsExpireAfterTheTimeToLive() {
        registry.apply(state("pod-a", 100L, SyncStatus.RUNNING, List.of(), null));
        clock.advance(TTL.plusSeconds(1));

        assertThat(registry.find(runId)).isEmpty();
        assertThat(registry.find(null)).isEmpty();
        assertThat(registry.size()).isZero();
    }

    private LibrarySyncState state(final String owner, final long epoch, final SyncStatus status,
                                   final List<String> codexIds, final String customerId) {
        return new LibrarySyncState(runId, KEY, "channel", owner, epoch, status, codexIds, customerId,
                clock.instant());
    }

    private LibrarySyncCancelRequested cancel(final ApiKeyFingerprint key) {
        return new LibrarySyncCancelRequested(runId, key, clock.instant());
    }

    /** Clock the tests move forward explicitly. */
    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(final Instant start) {
            this.now = start;
        }

        void advance(final Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
