/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * The direct message (DM) to one Discord user.
 *
 * @param userId the Discord user id; personal data
 */
public record DiscordUserDestination(String userId) implements Destination {
    public DiscordUserDestination {
        Texts.requireSnowflake(userId, "userId");
    }

    @Override
    public String toString() {
        return "DiscordUserDestination[hidden]";
    }
}
