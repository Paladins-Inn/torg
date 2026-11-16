/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

/**
 * Target recipient scope for an event-driven user notification (ADR-024).
 *
 * <p>Supports addressing either a single session notification channel or all currently
 * authenticated user sessions (prepared for administrative broadcast use).</p>
 */
public sealed interface NotificationTarget
        permits NotificationTarget.SessionChannel, NotificationTarget.AllAuthenticatedUsers {

    NotificationTarget ALL_AUTHENTICATED = new AllAuthenticatedUsers();

    /**
     * Targets a single browser session identified by its opaque notification channel ID.
     *
     * @param channelId opaque session notification channel identifier
     */
    record SessionChannel(String channelId) implements NotificationTarget {
    }

    /**
     * Targets every currently authenticated user session across reader and administrative surfaces,
     * excluding anonymous sessions.
     */
    record AllAuthenticatedUsers() implements NotificationTarget {
    }

    static NotificationTarget session(final String channelId) {
        return new SessionChannel(channelId);
    }

    static NotificationTarget allAuthenticatedUsers() {
        return ALL_AUTHENTICATED;
    }
}
