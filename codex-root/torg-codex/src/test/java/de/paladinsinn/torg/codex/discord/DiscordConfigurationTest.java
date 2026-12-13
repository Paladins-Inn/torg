/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.discord.client.DiscordCommandRegistrar;
import de.paladinsinn.torg.codex.discord.client.DiscordMessagingPort;
import de.paladinsinn.torg.codex.discord.client.DiscordRestClientAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Wiring of the outbound Discord beans that the end-to-end test replaces by a mock (ADR-038).
 */
class DiscordConfigurationTest {

    private final DiscordConfiguration configuration = new DiscordConfiguration();

    @Test
    void messagingPortTalksToTheConfiguredDiscordApi() {
        DiscordProperties properties = new DiscordProperties();
        properties.setApplicationId("app");
        properties.setBotToken("token");

        DiscordMessagingPort port = configuration.discordMessagingPort(properties, RestClient.builder());

        assertThat(port).isInstanceOf(DiscordRestClientAdapter.class);
    }

    @Test
    void commandRegistrarUsesTheMessagingPort() {
        assertThat(configuration.discordCommandRegistrar(mock(DiscordMessagingPort.class)))
                .isInstanceOf(DiscordCommandRegistrar.class);
    }
}
