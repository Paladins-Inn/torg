/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.core.security.discord;

import de.paladinsinn.torg.core.security.discord.DiscordMessages.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordJsonTest {

    /** The default mapper, as used by Spring: Discord omits "focused" unless it is true. */
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final JsonMapper defaultMapper = JsonMapper.builder().build();

    @Test
    void guildSlashCommand() throws Exception {
        String json = """
                {"id":"1","type":2,"token":"tok","application_id":"app","guild_id":"g1","version":1,
                 "channel_id":"c","locale":"de",
                 "member":{"user":{"id":"u1","username":"alice","avatar":"x"},"roles":[],"nick":"A"},
                 "data":{"id":"d","name":"codex","type":1,"options":[
                    {"name":"show","type":1,"options":[
                      {"name":"area","type":3,"value":"races"},
                      {"name":"entry","type":3,"value":"Elf","focused":false}]}]}}
                """;

        DiscordInteraction i = mapper.readValue(json, DiscordInteraction.class);

        assertThat(i.applicationId()).isEqualTo("app");
        assertThat(i.guildId()).isEqualTo("g1");
        assertThat(i.locale()).isEqualTo("de");
        assertThat(i.inGuild()).isTrue();
        assertThat(i.type()).isEqualTo(DiscordInteraction.APPLICATION_COMMAND);
        assertThat(i.invoker().orElseThrow().username()).isEqualTo("alice");
        assertThat(i.data().name()).isEqualTo("codex");
        assertThat(i.subCommand().orElseThrow().name()).isEqualTo("show");
        assertThat(i.optionValue("area")).contains("races");
        assertThat(i.optionValue("entry")).contains("Elf");
    }

    @Test
    void defaultMapperWorksWhenFocusedIsExplicit() throws Exception {
        String json = """
                {"id":"1","type":4,"data":{"name":"codex","options":[{"name":"show","type":1,"focused":false,
                 "options":[{"name":"entry","type":3,"value":"El","focused":true}]}]}}
                """;

        DiscordInteraction i = defaultMapper.readValue(json, DiscordInteraction.class);

        assertThat(i.focusedOption().orElseThrow().name()).isEqualTo("entry");
    }

    @Test
    void dmModalSubmit() throws Exception {
        String json = """
                {"id":"2","type":5,"token":"t2","application_id":"app",
                 "user":{"id":"u2","username":"bob"},
                 "data":{"custom_id":"register","components":[
                    {"type":1,"components":[{"type":4,"custom_id":"api_key","value":"abc"}]}]}}
                """;

        DiscordInteraction i = mapper.readValue(json, DiscordInteraction.class);

        assertThat(i.inGuild()).isFalse();
        assertThat(i.type()).isEqualTo(DiscordInteraction.MODAL_SUBMIT);
        assertThat(i.invoker().orElseThrow().id()).isEqualTo("u2");
        assertThat(i.data().customId()).isEqualTo("register");
        assertThat(i.modalValue("api_key")).contains("abc");
    }

    @Test
    void autocomplete() throws Exception {
        String json = """
                {"id":"3","type":4,"token":"t3","application_id":"app","guild_id":"g",
                 "member":{"user":{"id":"u3","username":"c"}},
                 "data":{"name":"codex","options":[{"name":"show","type":1,"options":[
                    {"name":"area","type":3,"value":"races"},
                    {"name":"entry","type":3,"value":"El","focused":true}]}]}}
                """;

        DiscordInteraction i = mapper.readValue(json, DiscordInteraction.class);

        assertThat(i.type()).isEqualTo(DiscordInteraction.APPLICATION_COMMAND_AUTOCOMPLETE);
        assertThat(i.focusedOption().orElseThrow().name()).isEqualTo("entry");
        assertThat(i.focusedOption().orElseThrow().value()).isEqualTo("El");
    }

    @Test
    void pingWithoutData() throws Exception {
        DiscordInteraction i = mapper.readValue("{\"id\":\"4\",\"type\":1}", DiscordInteraction.class);

        assertThat(i.type()).isEqualTo(DiscordInteraction.PING);
        assertThat(i.data()).isNull();
        assertThat(i.invoker()).isEmpty();
    }

    @Test
    void anEphemeralMessageIsPrivateAndMentionsNobody() {
        JsonNode json = mapper.valueToTree(InteractionResponse.ephemeral("Hello"));

        assertThat(json.get("type").asInt()).isEqualTo(4);
        assertThat(json.get("data").get("content").asString()).isEqualTo("Hello");
        assertThat(json.get("data").get("flags").asInt()).isEqualTo(DiscordMessages.EPHEMERAL);
        assertThat(json.get("data").get("allowed_mentions").get("parse")).isEmpty();
    }

    @Test
    void messageSerialisesSnakeCaseAndOmitsNulls() throws Exception {
        Message m = Message.embeds("hi",
                List.of(new Embed("T", null, null, 5, List.of(new Field("n", "v", true)), null)), true);

        JsonNode n = mapper.readTree(mapper.writeValueAsString(m));

        assertThat(n.has("allowed_mentions")).isTrue();
        assertThat(n.has("allowedMentions")).isFalse();
        assertThat(n.get("allowed_mentions").get("parse")).isEmpty();
        assertThat(n.get("flags").asInt()).isEqualTo(64);
        JsonNode embed = n.get("embeds").get(0);
        assertThat(embed.has("url")).isFalse();
        assertThat(embed.has("description")).isFalse();
        assertThat(embed.has("footer")).isFalse();
        assertThat(embed.get("fields").get(0).get("inline").asBoolean()).isTrue();

        JsonNode plain = mapper.readTree(mapper.writeValueAsString(new Message("x", null, null, null)));
        assertThat(plain.propertyNames()).containsExactly("content");
    }

    @Test
    void responsesAndModalSerialise() throws Exception {
        JsonNode pong = mapper.readTree(mapper.writeValueAsString(InteractionResponse.pong()));
        assertThat(pong.has("data")).isFalse();
        assertThat(pong.get("type").asInt()).isEqualTo(1);

        Modal modal = new Modal("register", "Register",
                List.of(ModalRow.of(TextInput.shortText("api_key", "Key", "ph", 3, 50))));
        JsonNode n = mapper.readTree(mapper.writeValueAsString(InteractionResponse.modal(modal)));

        assertThat(n.get("type").asInt()).isEqualTo(9);
        assertThat(n.get("data").get("custom_id").asString()).isEqualTo("register");
        JsonNode input = n.get("data").get("components").get(0).get("components").get(0);
        assertThat(input.get("custom_id").asString()).isEqualTo("api_key");
        assertThat(input.get("min_length").asInt()).isEqualTo(3);
        assertThat(input.get("max_length").asInt()).isEqualTo(50);
        assertThat(input.get("required").asBoolean()).isTrue();
        assertThat(input.has("minLength")).isFalse();
    }
}
