/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.dcis.discord.DiscordMessages.InteractionResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The JSON that Discord receives: PONG without data, and private messages that mention nobody.
 */
class DiscordMessagesTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void aPongHasTypeOneAndNoData() {
        JsonNode json = mapper.valueToTree(InteractionResponse.pong());

        assertThat(json.get("type").asInt()).isEqualTo(1);
        assertThat(json.has("data")).isFalse();
    }

    @Test
    void anEphemeralMessageIsPrivateAndMentionsNobody() {
        JsonNode json = mapper.valueToTree(InteractionResponse.ephemeral("Hello"));

        assertThat(json.get("type").asInt()).isEqualTo(4);
        assertThat(json.get("data").get("content").asString()).isEqualTo("Hello");
        assertThat(json.get("data").get("flags").asInt()).isEqualTo(DiscordMessages.EPHEMERAL);
        assertThat(json.get("data").get("allowed_mentions").get("parse")).isEmpty();
    }
}
