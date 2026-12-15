/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A replica's watchdog found no heartbeat of a run within the stale timeout (ADR-023, amendment 2026-12-15).
 *
 * @param runId      sync run id
 * @param epoch      epoch of the run that went silent; ignored when a newer epoch already started
 * @param detectedBy replica whose watchdog detected it
 * @param detectedAt time of the detection
 */
public record LibrarySyncInterrupted(UUID runId, long epoch, String detectedBy, Instant detectedAt)
        implements ClusterEvent {

    public LibrarySyncInterrupted {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(detectedBy, "detectedBy");
        Objects.requireNonNull(detectedAt, "detectedAt");
    }
}
