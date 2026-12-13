/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FoundryDeckDescriptorTest {

    @Test
    void rendersOneDashSeparatedDocumentPerCardVerbatim() {
        List<DeckCard> cards = List.of(
                new DeckCard("01", "deck-core", 1),
                new DeckCard("IE-AY01", "infiniverse-jay-rutley-booster-aysle", 21));

        String yaml = FoundryDeckDescriptor.render("Aysle - Cosm Deck", cards, "webp");

        assertThat(yaml).isEqualTo(
                "name: Aysle - Cosm Deck 01\n"
                        + "sdfv: 0.6\n"
                        + "img: 01.webp\n"
                        + "back: back.webp\n"
                        + "qty: 1\n"
                        + "---\n"
                        + "name: Aysle - Cosm Deck IE-AY01\n"
                        + "sdfv: 0.6\n"
                        + "img: IE-AY01.webp\n"
                        + "back: back.webp\n"
                        + "qty: 1\n");
    }

    @Test
    void rejectsACardCodeContainingAColon() {
        List<DeckCard> cards = List.of(new DeckCard("01:evil", "deck-core", 1));
        assertThatThrownBy(() -> FoundryDeckDescriptor.render("Deck", cards, "webp"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsACardCodeContainingAHash() {
        List<DeckCard> cards = List.of(new DeckCard("01#x", "deck-core", 1));
        assertThatThrownBy(() -> FoundryDeckDescriptor.render("Deck", cards, "webp"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
