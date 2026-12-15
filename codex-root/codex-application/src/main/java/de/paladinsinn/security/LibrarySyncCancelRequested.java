/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The reader cancelled a running library sync (ADR-023, amendment 2026-12-15). The worker stops at its next heartbeat
 * and confirms with {@link SyncStatus#CANCELLED}.
 *
 * @param runId       sync run id
 * @param fingerprint fingerprint of the API key the run belongs to
 * @param requestedAt time of the cancel request
 */
public record LibrarySyncCancelRequested(UUID runId, ApiKeyFingerprint fingerprint, Instant requestedAt)
        implements ClusterEvent {

    public LibrarySyncCancelRequested {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(requestedAt, "requestedAt");
    }
}
