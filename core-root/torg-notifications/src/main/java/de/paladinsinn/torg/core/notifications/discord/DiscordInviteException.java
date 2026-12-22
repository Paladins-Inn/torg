/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

/** Discord refused an invitation request. The message names only a bounded reason code. */
public class DiscordInviteException extends RuntimeException {
    private final String reasonCode;

    public DiscordInviteException(String reasonCode) {
        super("Discord refused the invitation request: " + reasonCode);
        this.reasonCode = reasonCode;
    }

    /** @return the reason code, such as {@code discord-50013} */
    public String reasonCode() {
        return reasonCode;
    }
}
