/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

/**
 * Counts of active sessions. A session with a reader and an editorial sign-in counts in both {@code apiKey} and
 * {@code oidc}, so {@code total} is not the sum of the kinds.
 *
 * @param total    all active sessions
 * @param freeTier sessions without any sign-in
 * @param apiKey   sessions with a DriveThruRPG reader sign-in
 * @param oidc     sessions with an editorial OIDC sign-in
 */
public record SessionCounts(long total, long freeTier, long apiKey, long oidc) {

    /** No sessions. */
    public static final SessionCounts EMPTY = new SessionCounts(0, 0, 0, 0);

    /** Returns these counts plus one session of the given kind. */
    public SessionCounts plus(final SessionKind kind) {
        return new SessionCounts(total + 1,
                freeTier + (kind.freeTier() ? 1 : 0),
                apiKey + (kind.apiKey() ? 1 : 0),
                oidc + (kind.oidc() ? 1 : 0));
    }
}
