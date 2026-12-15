/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Values of the distributed library sync (ADR-023, amendment 2026-12-15): timing defaults and validation, the status
 * helpers and the null handling of the cluster events.
 */
class LibrarySyncValuesTest {

    private static final ApiKeyFingerprint KEY = ApiKeyFingerprint.of("reader-key");
    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void timingDefaultsDeriveFromTheHeartbeatInterval() {
        LibrarySyncProperties defaults = LibrarySyncProperties.defaults();
        assertThat(defaults.heartbeatInterval()).isEqualTo(Duration.ofSeconds(10));
        assertThat(defaults.staleTimeout()).isEqualTo(Duration.ofSeconds(30));
        assertThat(defaults.replayWindow()).isEqualTo(Duration.ofSeconds(40));
        assertThat(defaults.registryTtl()).isEqualTo(Duration.ofHours(2));
        assertThat(defaults.replicaId()).isNotBlank();

        LibrarySyncProperties custom = new LibrarySyncProperties(Duration.ofSeconds(5), null, null, null, " pod-a ");
        assertThat(custom.staleTimeout()).isEqualTo(Duration.ofSeconds(15));
        assertThat(custom.replayWindow()).isEqualTo(Duration.ofSeconds(20));
        assertThat(custom.replicaId()).isEqualTo("pod-a");

        LibrarySyncProperties explicit = new LibrarySyncProperties(Duration.ofSeconds(5), Duration.ofSeconds(20),
                Duration.ofMinutes(1), Duration.ofHours(1), " ");
        assertThat(explicit.staleTimeout()).isEqualTo(Duration.ofSeconds(20));
        assertThat(explicit.replayWindow()).isEqualTo(Duration.ofMinutes(1));
        assertThat(explicit.registryTtl()).isEqualTo(Duration.ofHours(1));
        assertThat(explicit.replicaId()).as("blank ids get a random one").isNotBlank();
    }

    @Test
    void timingIsValidated() {
        assertThatThrownBy(() -> new LibrarySyncProperties(Duration.ZERO, null, null, null, null))
                .hasMessageContaining("heartbeat-interval");
        assertThatThrownBy(() -> new LibrarySyncProperties(Duration.ofSeconds(-1), null, null, null, null))
                .hasMessageContaining("heartbeat-interval");
        assertThatThrownBy(() -> new LibrarySyncProperties(Duration.ofSeconds(10), Duration.ofSeconds(10), null,
                null, null)).hasMessageContaining("stale-timeout");
        assertThatThrownBy(() -> new LibrarySyncProperties(null, null, Duration.ZERO, null, null))
                .hasMessageContaining("replay-window");
        assertThatThrownBy(() -> new LibrarySyncProperties(null, null, Duration.ofSeconds(-1), null, null))
                .hasMessageContaining("replay-window");
        assertThatThrownBy(() -> new LibrarySyncProperties(null, null, null, Duration.ofSeconds(30), null))
                .hasMessageContaining("registry-ttl");
    }

    @Test
    void statusHelpersSeparateActiveAndFinishedRuns() {
        assertThat(SyncStatus.RUNNING.isActive()).isTrue();
        assertThat(SyncStatus.INTERRUPTED.isActive()).isTrue();
        assertThat(SyncStatus.CANCEL_REQUESTED.isActive()).isFalse();
        assertThat(SyncStatus.IDLE.isActive()).isFalse();

        assertThat(SyncStatus.COMPLETED.isTerminal()).isTrue();
        assertThat(SyncStatus.FAILED.isTerminal()).isTrue();
        assertThat(SyncStatus.REAUTH_REQUIRED.isTerminal()).isTrue();
        assertThat(SyncStatus.CANCELLED.isTerminal()).isTrue();
        assertThat(SyncStatus.RUNNING.isTerminal()).isFalse();
        assertThat(SyncStatus.INTERRUPTED.isTerminal()).isFalse();
        assertThat(SyncStatus.CANCEL_REQUESTED.isTerminal()).isFalse();
        assertThat(SyncStatus.IDLE.isTerminal()).isFalse();
    }

    @Test
    void eventsRequireTheirIdentityAndCopyTheCodexIds() {
        UUID runId = UUID.randomUUID();
        LibrarySyncState state = new LibrarySyncState(runId, KEY, null, "pod-a", 1L, SyncStatus.RUNNING, null, null,
                NOW);
        assertThat(state.ownedCodexIds()).isEmpty();
        assertThat(new LibrarySyncRun(runId, KEY, null, "", 0L, SyncStatus.RUNNING, null, null, NOW, 0L)
                .ownedCodexIds()).isEmpty();

        assertThatThrownBy(() -> new LibrarySyncState(null, KEY, null, "pod-a", 1L, SyncStatus.RUNNING, List.of(),
                null, NOW)).hasMessage("runId");
        assertThatThrownBy(() -> new LibrarySyncState(runId, null, null, "pod-a", 1L, SyncStatus.RUNNING, List.of(),
                null, NOW)).hasMessage("fingerprint");
        assertThatThrownBy(() -> new LibrarySyncState(runId, KEY, null, null, 1L, SyncStatus.RUNNING, List.of(),
                null, NOW)).hasMessage("owner");
        assertThatThrownBy(() -> new LibrarySyncState(runId, KEY, null, "pod-a", 1L, null, List.of(), null, NOW))
                .hasMessage("status");
        assertThatThrownBy(() -> new LibrarySyncState(runId, KEY, null, "pod-a", 1L, SyncStatus.RUNNING, List.of(),
                null, null)).hasMessage("sentAt");

        assertThatThrownBy(() -> new LibrarySyncRun(null, KEY, null, "", 0L, SyncStatus.RUNNING, null, null, NOW,
                0L)).hasMessage("runId");
        assertThatThrownBy(() -> new LibrarySyncRun(runId, null, null, "", 0L, SyncStatus.RUNNING, null, null, NOW,
                0L)).hasMessage("fingerprint");
        assertThatThrownBy(() -> new LibrarySyncRun(runId, KEY, null, null, 0L, SyncStatus.RUNNING, null, null, NOW,
                0L)).hasMessage("owner");
        assertThatThrownBy(() -> new LibrarySyncRun(runId, KEY, null, "", 0L, null, null, null, NOW, 0L))
                .hasMessage("status");
        assertThatThrownBy(() -> new LibrarySyncRun(runId, KEY, null, "", 0L, SyncStatus.RUNNING, null, null, null,
                0L)).hasMessage("lastSeen");

        assertThatThrownBy(() -> new LibrarySyncCancelRequested(null, KEY, NOW)).hasMessage("runId");
        assertThatThrownBy(() -> new LibrarySyncCancelRequested(runId, null, NOW)).hasMessage("fingerprint");
        assertThatThrownBy(() -> new LibrarySyncCancelRequested(runId, KEY, null)).hasMessage("requestedAt");

        assertThatThrownBy(() -> new LibrarySyncInterrupted(null, 1L, "pod-a", NOW)).hasMessage("runId");
        assertThatThrownBy(() -> new LibrarySyncInterrupted(runId, 1L, null, NOW)).hasMessage("detectedBy");
        assertThatThrownBy(() -> new LibrarySyncInterrupted(runId, 1L, "pod-a", null)).hasMessage("detectedAt");
    }

    @Test
    void theRegistryRequiresItsClockAndTimeToLive() {
        assertThatThrownBy(() -> new LibrarySyncRegistry(Duration.ofHours(1), null)).hasMessage("clock");
        assertThatThrownBy(() -> new LibrarySyncRegistry(null, java.time.Clock.systemUTC())).hasMessage("ttl");
    }
}
