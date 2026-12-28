/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.codex.api.observability.UserRequestClassification;
import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.RequestTier;
import de.paladinsinn.torg.core.security.discord.DiscordInteractionController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Without the {@code discord} profile the application runs unchanged and {@code /discord/**} does not exist (RE02).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DiscordAdapterDisabledTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Test
    void interactionsEndpointIsAbsentWhenTheAdapterIsDisabled() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();

        mockMvc.perform(post("/discord/interactions").contentType(MediaType.APPLICATION_JSON).content("{\"type\":1}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/discord")).andExpect(status().isNotFound());
        mockMvc.perform(get("/discord/anything")).andExpect(status().isNotFound());
        assertThat(webApplicationContext.getBeanNamesForType(DiscordInteractionController.class)).isEmpty();
    }

    @Test
    void springBootProvidesTheRestClientBuilderForAllOutboundClients() {
        assertThat(webApplicationContext.getBeanProvider(RestClient.Builder.class).getIfAvailable())
                .as("spring-boot-starter-restclient must be on the classpath (Spring Boot 4)").isNotNull();
    }

    @Test
    void discordRequestsHaveTheirOwnBoundedRouteCategory() {
        UserRequestClassification.Classification root =
                UserRequestClassification.classify(new MockHttpServletRequest("POST", "/discord"));
        UserRequestClassification.Classification interactions =
                UserRequestClassification.classify(new MockHttpServletRequest("POST", "/discord/interactions"));

        assertThat(root.tier()).isEqualTo(RequestTier.USER_REQUEST);
        assertThat(root.startRoute()).isEqualTo("discord");
        assertThat(interactions.startRoute()).isEqualTo("discord");
        assertThat(interactions.fallbackCompletionRoute()).isEqualTo("unmatched");
    }
}
