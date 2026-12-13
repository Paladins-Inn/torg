/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.card;

import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscordCardTest {

    private static final Embed EMBED = new Embed("t", null, "d", null, null, null);

    @Test
    void singleUsesTheSameEmbedOnBothSides() {
        DiscordCard card = DiscordCard.single(DiscordCard.Kind.TEASER, EMBED);

        assertThat(card.kind()).isEqualTo(DiscordCard.Kind.TEASER);
        assertThat(card.front()).containsExactly(EMBED);
        assertThat(card.full()).containsExactly(EMBED);
    }

    @Test
    void listsAreCopiedDefensively() {
        List<Embed> front = new ArrayList<>(List.of(EMBED));
        List<Embed> full = new ArrayList<>(List.of(EMBED));
        DiscordCard card = new DiscordCard(DiscordCard.Kind.ENTRY, front, full);

        front.clear();
        full.add(EMBED);

        assertThat(card.front()).hasSize(1);
        assertThat(card.full()).hasSize(1);
        assertThatThrownBy(() -> card.front().add(EMBED)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> card.full().add(EMBED)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void kindsAreAvailable() {
        assertThat(DiscordCard.Kind.values()).containsExactly(
                DiscordCard.Kind.ENTRY, DiscordCard.Kind.TEASER, DiscordCard.Kind.ABSENT);
        assertThat(DiscordCard.Kind.valueOf("ABSENT")).isEqualTo(DiscordCard.Kind.ABSENT);
    }
}
