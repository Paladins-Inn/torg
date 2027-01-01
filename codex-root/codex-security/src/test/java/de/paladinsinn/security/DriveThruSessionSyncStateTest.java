/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DriveThruSessionSyncState} invariants and transitions, and {@link SyncStatus}.
 */
class DriveThruSessionSyncStateTest {

    private static final UUID GENERATION = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Instant STARTED = Instant.parse("2026-12-12T10:00:00Z");

    @Test
    void factoriesCreateZeroBatchStates() {
        assertThat(DriveThruSessionSyncState.running(GENERATION, STARTED))
                .isEqualTo(new DriveThruSessionSyncState(GENERATION, SyncStatus.RUNNING, STARTED, 0));
        assertThat(DriveThruSessionSyncState.idle(GENERATION, STARTED))
                .isEqualTo(new DriveThruSessionSyncState(GENERATION, SyncStatus.IDLE, STARTED, 0));
    }

    @Test
    void transitionsKeepGenerationAndAreImmutable() {
        DriveThruSessionSyncState running = DriveThruSessionSyncState.running(GENERATION, STARTED);

        DriveThruSessionSyncState batched = running.withBatchApplied().withBatchApplied();
        DriveThruSessionSyncState completed = batched.withStatus(SyncStatus.COMPLETED);

        assertThat(running.appliedBatches()).isZero();
        assertThat(batched.appliedBatches()).isEqualTo(2);
        assertThat(batched.status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(completed.status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(completed.appliedBatches()).isEqualTo(2);
        assertThat(completed.syncGenerationId()).isEqualTo(GENERATION);
        assertThat(completed.startedAt()).isEqualTo(STARTED);
    }

    @Test
    void rejectsInvalidComponents() {
        assertThatThrownBy(() -> new DriveThruSessionSyncState(null, SyncStatus.IDLE, STARTED, 0))
                .isInstanceOf(NullPointerException.class).hasMessage("syncGenerationId");
        assertThatThrownBy(() -> new DriveThruSessionSyncState(GENERATION, null, STARTED, 0))
                .isInstanceOf(NullPointerException.class).hasMessage("status");
        assertThatThrownBy(() -> new DriveThruSessionSyncState(GENERATION, SyncStatus.IDLE, null, 0))
                .isInstanceOf(NullPointerException.class).hasMessage("startedAt");
        assertThatThrownBy(() -> new DriveThruSessionSyncState(GENERATION, SyncStatus.IDLE, STARTED, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sessionKeysAreNamespacedAndStatusesComplete() {
        assertThat(DriveThruSessionSyncState.SYNC_STATE_KEY)
                .isEqualTo(DriveThruSessionSyncState.class.getName() + ".state");
        assertThat(DriveThruSessionSyncState.LOGGED_OUT_KEY)
                .isEqualTo(DriveThruSessionSyncState.class.getName() + ".loggedOut");
        assertThat(SyncStatus.values()).containsExactly(
                SyncStatus.IDLE, SyncStatus.RUNNING, SyncStatus.COMPLETED, SyncStatus.FAILED, SyncStatus.REAUTH_REQUIRED,
                SyncStatus.INTERRUPTED, SyncStatus.CANCEL_REQUESTED, SyncStatus.CANCELLED);
        assertThat(SyncStatus.valueOf("FAILED")).isSameAs(SyncStatus.FAILED);
    }
}
