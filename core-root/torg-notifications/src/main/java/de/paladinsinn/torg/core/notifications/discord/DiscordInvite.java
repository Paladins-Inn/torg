/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import java.time.Instant;

/**
 * An invitation. Its code is a bearer credential until it is used or expires; it MUST NOT appear in logs, metrics, or
 * events, so {@code toString} hides it.
 *
 * @param code      the invitation code
 * @param url       the invitation link
 * @param expiresAt the end of the validity
 */
public record DiscordInvite(String code, String url, Instant expiresAt) {
    @Override
    public String toString() {
        return "DiscordInvite[hidden, expiresAt=" + expiresAt + "]";
    }
}
