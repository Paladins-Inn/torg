/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * State of a library sync run as its worker reports it: the heartbeat, sent every heartbeat interval, and every status
 * change (ADR-023).
 *
 * <p>It carries the complete set of codex ids the worker has found so far, so a replica that missed earlier events
 * is complete after one heartbeat. It carries no token and no session id. It names the user profile of the run by its
 * id only, so a replica that restarts the run still tells the profile about a failure (ADR-055); a replica of an
 * older release ignores the field, and a state without it keeps the profile that the replica already knows.</p>
 *
 * @param runId         sync run id ({@code syncGenerationId} of the session)
 * @param fingerprint   fingerprint of the API key the run belongs to
 * @param channelId     notification channel of the session, or {@code null}
 * @param owner         replica running the worker
 * @param epoch         start or restart of the run (epoch milliseconds of the claim); a higher epoch supersedes
 * @param status        status reported by the worker
 * @param ownedCodexIds complete set of codex ids found by this worker so far
 * @param customerId    DriveThruRPG customer id, or {@code null} while unknown
 * @param sentAt        time the worker sent the state
 * @param profileId     user profile of an OpenID Connect sign-in, or {@code null} for a DriveThruRPG sign-in or a
 *                      state of an older release
 */
public record LibrarySyncState(
        UUID runId,
        ApiKeyFingerprint fingerprint,
        String channelId,
        String owner,
        long epoch,
        SyncStatus status,
        List<String> ownedCodexIds,
        String customerId,
        Instant sentAt,
        UUID profileId) implements ClusterEvent {

    public LibrarySyncState {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(sentAt, "sentAt");
        ownedCodexIds = ownedCodexIds == null ? List.of() : List.copyOf(ownedCodexIds);
    }

    /**
     * A state without a user profile.
     *
     * @param runId         sync run id ({@code syncGenerationId} of the session)
     * @param fingerprint   fingerprint of the API key the run belongs to
     * @param channelId     notification channel of the session, or {@code null}
     * @param owner         replica running the worker
     * @param epoch         start or restart of the run (epoch milliseconds of the claim); a higher epoch supersedes
     * @param status        status reported by the worker
     * @param ownedCodexIds complete set of codex ids found by this worker so far
     * @param customerId    DriveThruRPG customer id, or {@code null} while unknown
     * @param sentAt        time the worker sent the state
     */
    public LibrarySyncState(final UUID runId, final ApiKeyFingerprint fingerprint, final String channelId,
                            final String owner, final long epoch, final SyncStatus status,
                            final List<String> ownedCodexIds, final String customerId, final Instant sentAt) {
        this(runId, fingerprint, channelId, owner, epoch, status, ownedCodexIds, customerId, sentAt, null);
    }
}
