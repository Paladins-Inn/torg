/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import de.paladinsinn.torg.core.security.discord.DiscordMessages.InteractionResponse;

import java.util.List;
import java.util.Map;

/**
 * The commands of an application with a Discord bot (ADR-038): the application provides one bean of this type.
 * {@code torg-security} verifies every request before it reaches the commands. The commands apply the
 * {@link DiscordRateLimiter} to the Discord user, and neither they nor {@code torg-security} log the continuation
 * token, the options, or the Discord ID of an interaction.
 */
public interface DiscordCommands {
    /**
     * Answers a verified interaction, the ping of Discord included, within the three seconds that Discord waits.
     *
     * @param interaction the verified interaction.
     * @return the immediate answer.
     */
    InteractionResponse dispatch(DiscordInteraction interaction);

    /**
     * @return the definitions of all slash commands of the bot in the format of the Discord REST API; the registration
     *         replaces every command of the Discord application with them.
     */
    List<Map<String, Object>> definitions();
}
