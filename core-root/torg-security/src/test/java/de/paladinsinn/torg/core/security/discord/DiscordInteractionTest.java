/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.core.security.discord;

import de.paladinsinn.torg.core.security.discord.DiscordInteraction.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordInteractionTest {

    private static DiscordInteraction of(String guildId, Member member, User user, Data data) {
        return new DiscordInteraction("1", 2, "tok", "app", "de", guildId, member, user, data);
    }

    private static Option opt(String name, String value, boolean focused) {
        return new Option(name, 3, value, focused, null);
    }

    private static Data dataWithSub(Option... subOptions) {
        Option sub = new Option("show", 1, null, false, List.of(subOptions));
        return new Data("codex", List.of(sub), null, null);
    }

    @Test
    void invokerPrefersMemberUser() {
        User m = new User("m", "member");
        User u = new User("u", "dm");
        assertThat(of("g", new Member(m), u, null).invoker()).contains(m);
    }

    @Test
    void invokerFallsBackToUserWhenMemberHasNoUser() {
        User u = new User("u", "dm");
        assertThat(of("g", new Member(null), u, null).invoker()).contains(u);
        assertThat(of(null, null, u, null).invoker()).contains(u);
        assertThat(of(null, null, null, null).invoker()).isEmpty();
    }

    @Test
    void inGuild() {
        assertThat(of("123", null, null, null).inGuild()).isTrue();
        assertThat(of(null, null, null, null).inGuild()).isFalse();
        assertThat(of("  ", null, null, null).inGuild()).isFalse();
    }

    @Test
    void subCommand() {
        assertThat(of(null, null, null, null).subCommand()).isEmpty();
        assertThat(of(null, null, null, new Data("codex", null, null, null)).subCommand()).isEmpty();
        assertThat(of(null, null, null, dataWithSub()).subCommand()).get().extracting(Option::name).isEqualTo("show");
    }

    @Test
    void optionValue() {
        DiscordInteraction i = of("g", null, null,
                dataWithSub(opt("area", "race", false), opt("entry", " ", false), opt("cosm", null, false)));

        assertThat(i.optionValue("area")).contains("race");
        assertThat(i.optionValue("entry")).isEmpty();
        assertThat(i.optionValue("cosm")).isEmpty();
        assertThat(i.optionValue("other")).isEmpty();
        assertThat(of(null, null, null, null).optionValue("area")).isEmpty();
    }

    @Test
    void focusedOption() {
        DiscordInteraction i = of("g", null, null, dataWithSub(opt("area", "race", false), opt("entry", "el", true)));

        assertThat(i.focusedOption()).get().extracting(Option::name).isEqualTo("entry");
        assertThat(of("g", null, null, dataWithSub(opt("area", "race", false))).focusedOption()).isEmpty();
        assertThat(of(null, null, null, null).focusedOption()).isEmpty();
    }

    @Test
    void modalValue() {
        Data data = new Data(null, null, "modal", List.of(
                new ActionRow(List.of(new Component("blank", " "), new Component("nullval", null))),
                new ActionRow(List.of(new Component("key", "secret")))));
        DiscordInteraction i = of(null, null, null, data);

        assertThat(i.modalValue("key")).contains("secret");
        assertThat(i.modalValue("blank")).isEmpty();
        assertThat(i.modalValue("nullval")).isEmpty();
        assertThat(i.modalValue("missing")).isEmpty();
        assertThat(of(null, null, null, null).modalValue("key")).isEmpty();
    }

    @Test
    void compactConstructorsNormaliseNullsAndCopy() {
        assertThat(new Data("n", null, "c", null).options()).isEmpty();
        assertThat(new Data("n", null, "c", null).components()).isEmpty();
        assertThat(new Option("n", 1, null, false, null).options()).isEmpty();
        assertThat(new ActionRow(null).components()).isEmpty();

        List<Option> mutable = new ArrayList<>(List.of(opt("a", "b", false)));
        Data data = new Data("n", mutable, "c", List.of());
        mutable.clear();
        assertThat(data.options()).hasSize(1);
    }

    @Test
    void constants() {
        assertThat(DiscordInteraction.PING).isEqualTo(1);
        assertThat(DiscordInteraction.APPLICATION_COMMAND).isEqualTo(2);
        assertThat(DiscordInteraction.MESSAGE_COMPONENT).isEqualTo(3);
        assertThat(DiscordInteraction.APPLICATION_COMMAND_AUTOCOMPLETE).isEqualTo(4);
        assertThat(DiscordInteraction.MODAL_SUBMIT).isEqualTo(5);
    }

    @Test
    void aCommandWithoutSubCommandHasItsOwnOptions() {
        DiscordInteraction i = of(null, null, null, new Data("link",
                List.of(opt("code", "ABCD-1234", false), opt("blank", " ", true), opt("null", null, false)), null, null));

        assertThat(i.subCommand()).isEmpty();
        assertThat(i.optionValue("code")).contains("ABCD-1234");
        assertThat(i.optionValue("blank")).isEmpty();
        assertThat(i.optionValue("null")).isEmpty();
        assertThat(i.optionValue("other")).isEmpty();
        assertThat(i.focusedOption()).get().extracting(Option::name).isEqualTo("blank");
        assertThat(of(null, null, null, new Data("link", null, null, null)).optionValue("code")).isEmpty();
    }
}
