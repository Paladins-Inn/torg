/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A replica's view of one library sync run, built from the cluster events (ADR-023).
 *
 * @param runId         sync run id
 * @param fingerprint   fingerprint of the API key the run belongs to
 * @param channelId     notification channel of the session, or {@code null}
 * @param owner         replica running the worker, empty while unknown
 * @param epoch         start or restart of the run (epoch milliseconds); a higher epoch supersedes
 * @param status        current status
 * @param ownedCodexIds codex ids found so far (union over restarts; empty once cancelled)
 * @param customerId    DriveThruRPG customer id, or {@code null} while unknown
 * @param lastSeen      time this replica last received a heartbeat or status of the run
 * @param revision      increases whenever status, codex ids or customer id change; sessions remember the revision
 *                      they merged
 * @param profileId     user profile of an OpenID Connect sign-in, or {@code null} while unknown or for a DriveThruRPG
 *                      sign-in
 */
public record LibrarySyncRun(
        UUID runId,
        ApiKeyFingerprint fingerprint,
        String channelId,
        String owner,
        long epoch,
        SyncStatus status,
        List<String> ownedCodexIds,
        String customerId,
        Instant lastSeen,
        long revision,
        UUID profileId) {

    public LibrarySyncRun {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(lastSeen, "lastSeen");
        ownedCodexIds = ownedCodexIds == null ? List.of() : List.copyOf(ownedCodexIds);
    }

    /**
     * A run without a known user profile.
     *
     * @param runId         sync run id
     * @param fingerprint   fingerprint of the API key the run belongs to
     * @param channelId     notification channel of the session, or {@code null}
     * @param owner         replica running the worker, empty while unknown
     * @param epoch         start or restart of the run (epoch milliseconds); a higher epoch supersedes
     * @param status        current status
     * @param ownedCodexIds codex ids found so far (union over restarts; empty once cancelled)
     * @param customerId    DriveThruRPG customer id, or {@code null} while unknown
     * @param lastSeen      time this replica last received a heartbeat or status of the run
     * @param revision      increases whenever status, codex ids or customer id change
     */
    public LibrarySyncRun(final UUID runId, final ApiKeyFingerprint fingerprint, final String channelId,
                          final String owner, final long epoch, final SyncStatus status,
                          final List<String> ownedCodexIds, final String customerId, final Instant lastSeen,
                          final long revision) {
        this(runId, fingerprint, channelId, owner, epoch, status, ownedCodexIds, customerId, lastSeen, revision, null);
    }
}
