/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The registration of the command {@code /link} with the REST API of Discord (ADR-038), against WireMock (ADR-012): the
 * mapping {@code mappings/discord/register-commands.json} answers the registration of the application {@code app-test}.
 */
@WireMockTest
@ExtendWith(OutputCaptureExtension.class)
class DiscordCommandRegistrarTest {
    private static final String TOKEN = "bot-secret";

    private DiscordCommandRegistrar registrar(final WireMockRuntimeInfo server, final String applicationId) {
        return new DiscordCommandRegistrar(RestClient.builder().baseUrl(server.getHttpBaseUrl()).build(),
                applicationId, TOKEN, DiscordReplies.fromBundle());
    }

    @Test
    @SuppressWarnings("unchecked")
    void theCommandIsLinkWithTheRequiredCodeAndTranslatedDescriptions() {
        List<Map<String, Object>> commands = new DiscordCommandRegistrar(RestClient.create(), "app-test", TOKEN,
                DiscordReplies.fromBundle()).commands();

        assertThat(commands).hasSize(1);
        Map<String, Object> command = commands.getFirst();
        assertThat(command).containsEntry("name", "link").containsEntry("type", 1);
        assertThat((String) command.get("description")).contains("Links your Discord account");
        assertThat((Map<String, String>) command.get("description_localizations"))
                .containsOnlyKeys("de", "fr", "es-ES", "es-419").containsEntry("de",
                        "Verknüpft dein Discord-Konto mit deinem DCIS-Profil");
        List<Map<String, Object>> options = (List<Map<String, Object>>) command.get("options");
        assertThat(options).hasSize(1);
        assertThat(options.getFirst()).containsEntry("name", "code").containsEntry("required", true);
        assertThat((Map<String, String>) options.getFirst().get("description_localizations"))
                .containsOnlyKeys("de", "fr", "es-ES", "es-419");
    }

    @Test
    void everyLocalizationKeyIsALocaleOfDiscord() {
        List<String> discordLocales = List.of("id", "da", "de", "en-GB", "en-US", "es-ES", "es-419", "fr", "hr", "it",
                "lt", "hu", "nl", "no", "pl", "pt-BR", "ro", "fi", "sv-SE", "vi", "tr", "cs", "el", "bg", "ru", "uk",
                "hi", "th", "zh-CN", "ja", "zh-TW", "ko");

        for (Locale language : DiscordReplies.LANGUAGES) {
            assertThat(DiscordCommandRegistrar.discordLocales(language)).isNotEmpty().isSubsetOf(discordLocales);
        }
        assertThat(DiscordCommandRegistrar.discordLocales(Locale.forLanguageTag("es")))
                .containsExactly("es-ES", "es-419");
    }

    @Test
    void registersTheCommandWithTheBotTokenOnStartup(final WireMockRuntimeInfo server, final CapturedOutput output) {
        registrar(server, "app-test").registerOnStartup();

        verify(putRequestedFor(urlPathEqualTo("/applications/app-test/commands"))
                .withRequestBody(equalToJson("[{\"name\":\"link\",\"options\":[{\"name\":\"code\"}]}]", true, true)));
        assertThat(output.getAll()).contains("Discord command registered").doesNotContain(TOKEN);
    }

    @Test
    void aFailedRegistrationIsLoggedAndDoesNotStopTheApplication(final WireMockRuntimeInfo server,
                                                                final CapturedOutput output) {
        stubFor(put(urlPathEqualTo("/applications/app-broken/commands")).willReturn(serverError()));

        registrar(server, "app-broken").registerOnStartup();

        assertThat(output.getAll()).contains("Discord command registration failed").doesNotContain(TOKEN);
    }
}
