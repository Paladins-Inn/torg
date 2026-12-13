/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.client;

import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Message;

import java.util.List;
import java.util.Map;

/**
 * Outbound port to the Discord REST API (ADR-038).
 */
public interface DiscordMessagingPort {

    /**
     * Replaces the deferred original response of an interaction.
     *
     * @param interactionToken continuation token of the interaction
     * @param message          new content
     */
    void editOriginal(String interactionToken, Message message);

    /**
     * Sends an additional message for an interaction.
     *
     * @param interactionToken continuation token of the interaction
     * @param message          message to send
     */
    void followUp(String interactionToken, Message message);

    /**
     * Replaces all global slash commands of the application.
     *
     * @param commands command definitions
     */
    void registerCommands(List<Map<String, Object>> commands);
}
