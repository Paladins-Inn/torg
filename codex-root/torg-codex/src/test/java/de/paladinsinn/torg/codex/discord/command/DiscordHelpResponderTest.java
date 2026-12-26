/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Message;
import org.junit.jupiter.api.Test;

import java.io.UncheckedIOException;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscordHelpResponderTest {

    @Test
    void withoutUrlHasNoLink() {
        Embed embed = new DiscordHelpResponder(null).help(true).embeds().getFirst();

        assertThat(embed.title()).isEqualTo("Torg Codex on Discord");
        assertThat(embed.url()).isNull();
        assertThat(embed.description()).doesNotContain("Documentation:");
        assertThat(embed.fields()).hasSize(7);
        assertThat(embed.fields().getFirst().name()).isEqualTo("/codex register");
        assertThat(embed.fields()).allMatch(f -> !f.inline());
        assertThat(embed.color()).isEqualTo(0x2980B9);
    }

    @Test
    void blankUrlIsIgnored() {
        Embed embed = new DiscordHelpResponder("   ").help(true).embeds().getFirst();

        assertThat(embed.url()).isNull();
        assertThat(embed.description()).doesNotContain("Documentation:");
    }

    @Test
    void urlIsStrippedAndAppended() {
        Embed embed = new DiscordHelpResponder("  https://docs.example/help ").help(false).embeds().getFirst();

        assertThat(embed.url()).isEqualTo("https://docs.example/help");
        assertThat(embed.description()).endsWith("\n\nDocumentation: https://docs.example/help");
    }

    @Test
    void ephemeralFlagIsHonoured() {
        DiscordHelpResponder responder = new DiscordHelpResponder("");

        Message hidden = responder.help(true);
        Message shown = responder.help(false);

        assertThat(hidden.ephemeral()).isTrue();
        assertThat(shown.ephemeral()).isFalse();
        assertThat(hidden.content()).isNull();
    }

    @Test
    void customPropertiesStopAtFirstMissingField() {
        Properties texts = new Properties();
        texts.setProperty("title", "T");
        texts.setProperty("description", "D");
        texts.setProperty("field.1.name", "n1");
        texts.setProperty("field.1.value", "v1");
        texts.setProperty("field.3.name", "skipped");

        Embed embed = new DiscordHelpResponder(texts, null).help(true).embeds().getFirst();

        assertThat(embed.fields()).hasSize(1);
        assertThat(embed.fields().getFirst().value()).isEqualTo("v1");
        assertThat(embed.title()).isEqualTo("T");
    }

    @Test
    void noFieldsGivesNullFieldList() {
        Properties texts = new Properties();
        texts.setProperty("title", "T");
        texts.setProperty("description", "D");

        Embed embed = new DiscordHelpResponder(texts, null).help(true).embeds().getFirst();

        assertThat(embed.fields()).isNull();
    }

    @Test
    void missingResourceFails() {
        assertThatThrownBy(() -> DiscordHelpResponder.load("discord/does-not-exist.properties"))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining("discord/does-not-exist.properties");
    }
}
