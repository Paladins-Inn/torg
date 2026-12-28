/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The definition of the command {@code /link} that torg-security registers with Discord (ADR-038).
 */
class DiscordLinkCommandTest {
    @Test
    @SuppressWarnings("unchecked")
    void theCommandIsLinkWithTheRequiredCodeAndTranslatedDescriptions() {
        List<Map<String, Object>> commands = new DiscordLinkCommand(DiscordReplies.fromBundle()).definitions();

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
            assertThat(DiscordLinkCommand.discordLocales(language)).isNotEmpty().isSubsetOf(discordLocales);
        }
        assertThat(DiscordLinkCommand.discordLocales(Locale.forLanguageTag("es")))
                .containsExactly("es-ES", "es-419");
    }
}
