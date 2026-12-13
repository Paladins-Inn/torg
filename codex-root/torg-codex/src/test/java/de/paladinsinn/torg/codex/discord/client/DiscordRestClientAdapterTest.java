/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.discord.client;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Message;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@WireMockTest
class DiscordRestClientAdapterTest {

    private DiscordRestClientAdapter adapter;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wm) {
        RestClient client = RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()))
                .baseUrl(wm.getHttpBaseUrl()).build();
        adapter = new DiscordRestClientAdapter(client, "app-1", "bot-secret");
    }

    @Test
    void editOriginalPatchesOriginalMessage() {
        adapter.editOriginal("token-1", Message.text("hello", true));

        verify(patchRequestedFor(urlPathEqualTo("/webhooks/app-1/token-1/messages/@original"))
                .withRequestBody(equalToJson("""
                        {"content":"hello","flags":64,"allowed_mentions":{"parse":[]}}
                        """, false, false)));
    }

    @Test
    void followUpPostsEmbeds() {
        Message m = Message.embeds(null, List.of(new Embed("Title", null, "Desc", 1, null, null)), false);

        adapter.followUp("token-1", m);

        verify(postRequestedFor(urlPathEqualTo("/webhooks/app-1/token-1"))
                .withRequestBody(matchingJsonPath("$.embeds[0].title", equalTo("Title")))
                .withRequestBody(equalToJson("""
                        {"embeds":[{"title":"Title","description":"Desc","color":1}],"allowed_mentions":{"parse":[]}}
                        """, false, false))
                .withRequestBody(matchingJsonPath("$[?(!@.content)]"))
                .withRequestBody(matchingJsonPath("$[?(!@.flags)]")));
    }

    @Test
    void registerCommandsSendsBotAuthorization() {
        adapter.registerCommands(List.of(Map.of("name", "codex", "type", 1)));

        verify(putRequestedFor(urlPathEqualTo("/applications/app-1/commands"))
                .withHeader("Authorization", equalTo("Bot bot-secret"))
                .withRequestBody(equalToJson("[{\"name\":\"codex\",\"type\":1}]")));
    }

    @Test
    void errorResponseSurfacesAsException() {
        assertThatThrownBy(() -> adapter.followUp("token-expired", Message.text("x", false)))
                .isInstanceOf(RestClientResponseException.class)
                .hasMessageContaining("404");
    }
}
