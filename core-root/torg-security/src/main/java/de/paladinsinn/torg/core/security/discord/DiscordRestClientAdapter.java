/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import de.paladinsinn.torg.core.security.discord.DiscordMessages.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * {@link RestClient} adapter for the Discord REST API (ADR-038).
 *
 * <p>Interaction follow-ups use the webhook endpoints, which are authorized by the interaction token in the path;
 * command registration uses the bot token. Neither the token nor the URL is ever logged.</p>
 */
@RequiredArgsConstructor
public class DiscordRestClientAdapter implements DiscordMessagingPort {

    private final RestClient restClient;
    private final String applicationId;
    private final String botToken;

    @Override
    public void editOriginal(final String interactionToken, final Message message) {
        restClient.patch()
                .uri("/webhooks/{applicationId}/{token}/messages/@original", applicationId, interactionToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(message)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void followUp(final String interactionToken, final Message message) {
        restClient.post()
                .uri("/webhooks/{applicationId}/{token}", applicationId, interactionToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(message)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void registerCommands(final List<Map<String, Object>> commands) {
        restClient.put()
                .uri("/applications/{applicationId}/commands", applicationId)
                .header(HttpHeaders.AUTHORIZATION, "Bot " + botToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(commands)
                .retrieve()
                .toBodilessEntity();
    }
}
