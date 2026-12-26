/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The texts of the bot (ADR-044): the language of the Discord user, British English as fallback, and a bundle that is
 * complete in every language of the DCIS.
 */
class DiscordRepliesTest {
    private final DiscordReplies replies = DiscordReplies.fromBundle();

    @Test
    void usesTheLanguageThatDiscordSends() {
        assertThat(replies.message("discord.reply.unknown", "de")).contains("Dieser Befehl ist unbekannt");
        assertThat(replies.message("discord.reply.unknown", "de-DE")).contains("Dieser Befehl ist unbekannt");
        assertThat(replies.message("discord.reply.unknown", "fr")).contains("Cette commande est inconnue");
        assertThat(replies.message("discord.reply.unknown", "es-ES")).contains("Este comando no se conoce");
        assertThat(replies.message("discord.reply.unknown", "en-US")).contains("This command is not known");
    }

    @Test
    void fallsBackToBritishEnglishForAMissingOrUnknownLanguage() {
        String english = replies.message("discord.reply.unknown", "en");

        assertThat(replies.message("discord.reply.unknown", null)).isEqualTo(english);
        assertThat(replies.message("discord.reply.unknown", " ")).isEqualTo(english);
        assertThat(replies.message("discord.reply.unknown", "ja")).isEqualTo(english);
    }

    @Test
    void theServerLocaleNeverLeaksIntoTheReplies() {
        Locale server = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMAN);

            assertThat(DiscordReplies.fromBundle().message("discord.reply.unknown", "ja"))
                    .contains("This command is not known");
        } finally {
            Locale.setDefault(server);
        }
    }

    @Test
    void theBundleIsCompleteInEveryLanguage() {
        assertThat(ResourceBundleCompleteness.problems(DiscordReplies.BUNDLE,
                List.of(Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es")), List.of())).isEmpty();
    }

    @Test
    void everyReplyOfAnOutcomeExists() {
        for (DiscordInteractionDispatcher.Outcome outcome : DiscordInteractionDispatcher.Outcome.values()) {
            for (String language : List.of("en", "de", "fr", "es")) {
                assertThat(replies.message(outcome.key(), language)).isNotBlank();
            }
        }
    }
}
