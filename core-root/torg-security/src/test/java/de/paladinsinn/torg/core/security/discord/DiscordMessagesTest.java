/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.core.security.discord;

import de.paladinsinn.torg.core.security.discord.DiscordMessages.*;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordMessagesTest {

    @Test
    void responseFactories() {
        assertThat(InteractionResponse.pong()).isEqualTo(new InteractionResponse(1, null));

        Message m = Message.text("hi", false);
        InteractionResponse msg = InteractionResponse.message(m);
        assertThat(msg.type()).isEqualTo(InteractionResponse.MESSAGE_TYPE);
        assertThat(msg.data()).isSameAs(m);

        Message eph = (Message) InteractionResponse.deferred(true).data();
        assertThat(InteractionResponse.deferred(true).type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
        assertThat(eph.flags()).isEqualTo(DiscordMessages.EPHEMERAL);
        assertThat(eph.content()).isNull();
        assertThat(((Message) InteractionResponse.deferred(false).data()).flags()).isNull();

        InteractionResponse ac = InteractionResponse.autocomplete(List.of(new Choice("n", "v")));
        assertThat(ac.type()).isEqualTo(InteractionResponse.AUTOCOMPLETE_RESULT);
        assertThat(((Autocomplete) ac.data()).choices()).containsExactly(new Choice("n", "v"));

        Modal modal = new Modal("id", "t", List.of());
        InteractionResponse mr = InteractionResponse.modal(modal);
        assertThat(mr.type()).isEqualTo(InteractionResponse.MODAL_TYPE);
        assertThat(mr.data()).isSameAs(modal);
    }

    @Test
    void messageFactories() {
        Message text = Message.text("c", true);
        assertThat(text.content()).isEqualTo("c");
        assertThat(text.embeds()).isNull();
        assertThat(text.ephemeral()).isTrue();
        assertThat(text.allowedMentions()).isEqualTo(AllowedMentions.none());
        assertThat(text.allowedMentions().parse()).isEmpty();
        assertThat(Message.text("c", false).ephemeral()).isFalse();
        assertThat(Message.text("c", false).flags()).isNull();

        List<Embed> src = new ArrayList<>(List.of(new Embed("t", null, null, null, null, null)));
        Message emb = Message.embeds(null, src, false);
        src.clear();
        assertThat(emb.embeds()).hasSize(1);
        assertThat(emb.ephemeral()).isFalse();
        assertThat(Message.embeds("x", List.of(), true).ephemeral()).isTrue();
    }

    @Test
    void ephemeralChecksBit() {
        assertThat(new Message(null, null, 0, null).ephemeral()).isFalse();
        assertThat(new Message(null, null, 4, null).ephemeral()).isFalse();
        assertThat(new Message(null, null, 64 | 4, null).ephemeral()).isTrue();
    }

    @Test
    void embedCharacterCount() {
        assertThat(new Embed(null, null, null, null, null, null).characterCount()).isZero();
        assertThat(new Embed("abc", null, "de", null, null, null).characterCount()).isEqualTo(5);
        Embed full = new Embed("ab", "u", "cd", 1,
                List.of(new Field("n1", "v1", false), new Field(null, "v", true), new Field("n", null, true)),
                new Footer("foot"));
        assertThat(full.characterCount()).isEqualTo(2 + 2 + 4 + 1 + 1 + 4);
        assertThat(new Embed(null, null, null, null, null, new Footer(null)).characterCount()).isZero();
    }

    @Test
    void embedNormalisesFields() {
        assertThat(new Embed(null, null, null, null, List.of(), null).fields()).isNull();
        assertThat(new Embed(null, null, null, null, null, null).fields()).isNull();
        assertThat(new Embed(null, null, null, null, List.of(new Field("a", "b", false)), null).fields()).hasSize(1);
    }

    @Test
    void modalHelpers() {
        TextInput in = TextInput.shortText("cid", "Label", "ph", 2, 9);
        assertThat(in).isEqualTo(new TextInput(4, "cid", "Label", 1, 2, 9, true, "ph"));
        ModalRow row = ModalRow.of(in);
        assertThat(row.type()).isEqualTo(1);
        assertThat(row.components()).containsExactly(in);

        List<ModalRow> rows = new ArrayList<>(List.of(row));
        Modal modal = new Modal("id", "title", rows);
        rows.clear();
        assertThat(modal.components()).hasSize(1);
    }

    @Test
    void utilityClassIsNotInstantiable() throws Exception {
        Constructor<DiscordMessages> c = DiscordMessages.class.getDeclaredConstructor();
        assertThat(Modifier.isPrivate(c.getModifiers())).isTrue();
        c.setAccessible(true);
        assertThat(c.newInstance()).isNotNull();
    }
}
