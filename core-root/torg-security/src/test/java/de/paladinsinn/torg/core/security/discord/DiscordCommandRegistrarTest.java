/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The registration of the commands with the REST API of Discord (ADR-038), against WireMock (ADR-012): the mapping
 * {@code mappings/discord/register-commands.json} answers the registration of the application {@code app-1}.
 */
@WireMockTest
@ExtendWith(OutputCaptureExtension.class)
class DiscordCommandRegistrarTest {
    private static final String TOKEN = "bot-secret";

    private final DiscordCommands commands = mock(DiscordCommands.class);
    private final DiscordBotProperties properties = new DiscordBotProperties();

    @BeforeEach
    void setUp() {
        when(commands.definitions()).thenReturn(List.of(Map.of("name", "syn", "type", 1)));
    }

    private DiscordCommandRegistrar registrar(final WireMockRuntimeInfo server, final String applicationId) {
        return new DiscordCommandRegistrar(new DiscordRestClientAdapter(
                RestClient.builder().baseUrl(server.getHttpBaseUrl()).requestFactory(new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build())).build(),
                applicationId, TOKEN), commands,
                properties);
    }

    @Test
    void registersTheCommandsOfTheApplicationWithTheBotToken(final WireMockRuntimeInfo server,
                                                             final CapturedOutput output) {
        registrar(server, "app-1").registerOnStartup();

        verify(putRequestedFor(urlPathEqualTo("/applications/app-1/commands"))
                .withRequestBody(equalToJson("[{\"name\":\"syn\",\"type\":1}]")));
        assertThat(output.getAll()).contains("Discord commands registered").doesNotContain(TOKEN);
    }

    @Test
    void aFailedRegistrationIsLoggedWithoutTheTokenAndDoesNotStopTheApplication(final WireMockRuntimeInfo server,
                                                                                final CapturedOutput output) {
        registrar(server, "app-unknown").registerOnStartup();

        assertThat(output.getAll()).contains("Discord command registration failed").doesNotContain(TOKEN);
    }

    @Test
    void registersNothingOnRequest(final WireMockRuntimeInfo server) {
        properties.setRegisterCommands(false);

        registrar(server, "app-1").registerOnStartup();

        verify(0, putRequestedFor(urlPathEqualTo("/applications/app-1/commands")));
    }
}
