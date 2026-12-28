/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncCancelRequested;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncMetrics;
import de.paladinsinn.security.LibrarySyncRun;
import de.paladinsinn.security.LibrarySyncRunChanged;
import de.paladinsinn.security.SyncStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Library sync meters (observability concept, "Library sync and session metrics"; ADR-023):
 * active workers of this replica, finished runs by bounded reason, restarts, and stale runs counted once by the
 * replica whose watchdog interrupted a running epoch.
 */
class MicrometerLibrarySyncMetricsTest {

    private static final String REPLICA = "pod-a";
    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final ApiKeyFingerprint KEY = ApiKeyFingerprint.of("metrics-key");
    private static final long EPOCH = 100L;
    private static final List<String> REASONS = List.of(LibrarySyncMetrics.SUCCESS, LibrarySyncMetrics.INCOMPLETE,
            LibrarySyncMetrics.FAILED,
            LibrarySyncMetrics.REAUTH_REQUIRED, LibrarySyncMetrics.REJECTED, LibrarySyncMetrics.CANCELLED,
            LibrarySyncMetrics.STALE);

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerLibrarySyncMetrics metrics = new MicrometerLibrarySyncMetrics(registry, REPLICA);

    @Test
    void constructorRequiresRegistryAndReplica() {
        assertThatThrownBy(() -> new MicrometerLibrarySyncMetrics(null, REPLICA)).hasMessage("registry");
        assertThatThrownBy(() -> new MicrometerLibrarySyncMetrics(registry, null)).hasMessage("replicaId");
    }

    @Test
    void everyMeterExistsFromTheStartWithoutRunSpecificTags() {
        assertThat(registry.get(MicrometerLibrarySyncMetrics.ACTIVE).gauge().value()).isZero();
        assertThat(registry.get(MicrometerLibrarySyncMetrics.RESTARTED_METER).counter().count()).isZero();
        for (String reason : REASONS) {
            assertThat(registry.get(MicrometerLibrarySyncMetrics.ENDED_METER).tag("reason", reason).counter().count())
                    .isZero();
        }
        assertThat(registry.getMeters()).allSatisfy(meter -> assertThat(meter.getId().getTags())
                .allSatisfy(tag -> assertThat(tag.getKey()).isEqualTo("reason")));
    }

    @Test
    void workersRunsAndRestartsAreCounted() {
        metrics.workerStarted();
        metrics.workerStarted();
        metrics.workerStopped();
        metrics.ended(LibrarySyncMetrics.SUCCESS);
        metrics.ended(LibrarySyncMetrics.CANCELLED);
        metrics.ended(LibrarySyncMetrics.CANCELLED);
        metrics.restarted();

        assertThat(registry.get(MicrometerLibrarySyncMetrics.ACTIVE).gauge().value()).isEqualTo(1.0);
        assertThat(ended(LibrarySyncMetrics.SUCCESS)).isEqualTo(1.0);
        assertThat(ended(LibrarySyncMetrics.CANCELLED)).isEqualTo(2.0);
        assertThat(ended(LibrarySyncMetrics.FAILED)).isZero();
        assertThat(registry.get(MicrometerLibrarySyncMetrics.RESTARTED_METER).counter().count()).isEqualTo(1.0);
    }

    @Test
    void unknownReasonIsRejected() {
        assertThatThrownBy(() -> metrics.ended("superseded"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("superseded");
    }

    @Test
    void staleIsCountedOnlyWhenThisReplicasWatchdogInterruptedARunningEpoch() {
        metrics.onRunChanged(change(SyncStatus.RUNNING, SyncStatus.INTERRUPTED, interrupted(REPLICA)));

        assertThat(ended(LibrarySyncMetrics.STALE)).isEqualTo(1.0);

        metrics.onRunChanged(change(SyncStatus.RUNNING, SyncStatus.INTERRUPTED, interrupted("pod-b")));
        metrics.onRunChanged(change(SyncStatus.CANCEL_REQUESTED, SyncStatus.CANCELLED, interrupted(REPLICA)));
        metrics.onRunChanged(change(SyncStatus.RUNNING, SyncStatus.CANCELLED, interrupted(REPLICA)));
        metrics.onRunChanged(change(SyncStatus.RUNNING, SyncStatus.INTERRUPTED,
                new LibrarySyncCancelRequested(UUID.randomUUID(), KEY, NOW)));

        assertThat(ended(LibrarySyncMetrics.STALE)).as("other replica, cancel timeout or other cause").isEqualTo(1.0);
    }

    @Test
    void cancelIsCountedOnlyWhenThisReplicasWatchdogEndedAnUnconfirmedCancelRequest() {
        metrics.onRunChanged(change(SyncStatus.CANCEL_REQUESTED, SyncStatus.CANCELLED, interrupted(REPLICA)));

        assertThat(ended(LibrarySyncMetrics.CANCELLED)).isEqualTo(1.0);

        metrics.onRunChanged(change(SyncStatus.CANCEL_REQUESTED, SyncStatus.CANCELLED, interrupted("pod-b")));
        metrics.onRunChanged(change(SyncStatus.CANCEL_REQUESTED, SyncStatus.CANCEL_REQUESTED, interrupted(REPLICA)));
        metrics.onRunChanged(change(SyncStatus.INTERRUPTED, SyncStatus.CANCELLED, interrupted(REPLICA)));
        metrics.onRunChanged(change(SyncStatus.CANCEL_REQUESTED, SyncStatus.CANCELLED,
                new LibrarySyncCancelRequested(UUID.randomUUID(), KEY, NOW)));

        assertThat(ended(LibrarySyncMetrics.CANCELLED))
                .as("other replica, no status change, no cancel request or other cause").isEqualTo(1.0);
        assertThat(ended(LibrarySyncMetrics.STALE)).isZero();
    }

    private double ended(final String reason) {
        return registry.get(MicrometerLibrarySyncMetrics.ENDED_METER).tag("reason", reason).counter().count();
    }

    private static LibrarySyncInterrupted interrupted(final String detectedBy) {
        return new LibrarySyncInterrupted(UUID.randomUUID(), EPOCH, detectedBy, NOW);
    }

    private static LibrarySyncRunChanged change(final SyncStatus previous, final SyncStatus now, final Object cause) {
        LibrarySyncRun run = new LibrarySyncRun(UUID.randomUUID(), KEY, "channel", REPLICA, EPOCH, now, List.of(),
                null, NOW, 2L);
        return new LibrarySyncRunChanged(run, previous, cause);
    }
}
