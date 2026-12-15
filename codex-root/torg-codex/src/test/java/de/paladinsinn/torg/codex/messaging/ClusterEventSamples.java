/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncCancelRequested;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.security.SyncStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Sample cluster events of the messaging tests. */
final class ClusterEventSamples {

    static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("sample-api-key");
    static final Instant NOW = Instant.parse("2026-12-15T10:15:30Z");

    private ClusterEventSamples() {
    }

    static LibrarySyncState state() {
        return new LibrarySyncState(UUID.randomUUID(), FINGERPRINT, "channel-1", "replica-a", 4711L,
                SyncStatus.RUNNING, List.of("codex-1", "codex-2"), "customer-42", NOW);
    }

    static LibrarySyncCancelRequested cancelRequested() {
        return new LibrarySyncCancelRequested(UUID.randomUUID(), FINGERPRINT, NOW);
    }

    static LibrarySyncInterrupted interrupted() {
        return new LibrarySyncInterrupted(UUID.randomUUID(), 4711L, "replica-b", NOW);
    }
}
