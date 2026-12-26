/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reading of the interaction that Discord sends, and the access to the invoker and the options.
 */
class DiscordInteractionTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void readsACommandFromAGuildAndIgnoresUnknownFields() throws Exception {
        String json = "{\"id\":\"1\",\"type\":2,\"locale\":\"de\",\"token\":\"t\",\"guild_id\":\"9\","
                + "\"member\":{\"user\":{\"id\":\"710000000000000001\",\"username\":\"x\"},\"roles\":[]},"
                + "\"data\":{\"name\":\"link\",\"id\":\"5\",\"options\":[{\"name\":\"code\",\"type\":3,"
                + "\"value\":\"ABCD-1234\"}]}}";

        DiscordInteraction interaction = mapper.readValue(json, DiscordInteraction.class);

        assertThat(interaction.type()).isEqualTo(DiscordInteraction.APPLICATION_COMMAND);
        assertThat(interaction.locale()).isEqualTo("de");
        assertThat(interaction.invoker()).hasValueSatisfying(user -> assertThat(user.id())
                .isEqualTo("710000000000000001"));
        assertThat(interaction.optionValue("code")).contains("ABCD-1234");
        assertThat(interaction.optionValue("other")).isEmpty();
    }

    @Test
    void readsACommandFromADirectMessage() throws Exception {
        DiscordInteraction interaction = mapper.readValue(
                "{\"type\":2,\"user\":{\"id\":\"42\"},\"data\":{\"name\":\"link\"}}", DiscordInteraction.class);

        assertThat(interaction.invoker()).hasValueSatisfying(user -> assertThat(user.id()).isEqualTo("42"));
        assertThat(interaction.data().options()).isEmpty();
        assertThat(interaction.optionValue("code")).isEmpty();
    }

    @Test
    void aMemberWithoutUserFallsBackToTheUser() {
        DiscordInteraction memberOnly = new DiscordInteraction(2, null, new DiscordInteraction.Member(null),
                new DiscordInteraction.User("7"), null);
        DiscordInteraction nobody = new DiscordInteraction(1, null, null, null, null);

        assertThat(memberOnly.invoker()).hasValueSatisfying(user -> assertThat(user.id()).isEqualTo("7"));
        assertThat(nobody.invoker()).isEmpty();
        assertThat(nobody.optionValue("code")).isEmpty();
    }

    @Test
    void ignoresBlankOptionValues() {
        DiscordInteraction.Data data = new DiscordInteraction.Data("link", List.of(
                new DiscordInteraction.Option("code", " "), new DiscordInteraction.Option("empty", null)));
        DiscordInteraction interaction = new DiscordInteraction(2, null, null, null, data);

        assertThat(interaction.optionValue("code")).isEmpty();
        assertThat(interaction.optionValue("empty")).isEmpty();
        assertThat(new DiscordInteraction.Data("link", null).options()).isEmpty();
    }
}
