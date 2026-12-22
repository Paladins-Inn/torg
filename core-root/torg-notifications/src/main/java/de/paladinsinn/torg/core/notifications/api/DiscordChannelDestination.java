/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * A text channel in a Discord server. It MUST belong to the server of the tenant.
 *
 * @param guildId   the id of the Discord server
 * @param channelId the id of the Discord channel
 */
public record DiscordChannelDestination(String guildId, String channelId) implements Destination {
    public DiscordChannelDestination {
        Texts.requireSnowflake(guildId, "guildId");
        Texts.requireSnowflake(channelId, "channelId");
    }
}
