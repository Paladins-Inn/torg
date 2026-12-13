/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeckTest {

    private final UUID id = UUID.fromString("12345678-1234-1234-1234-1234567890ab");

    private Deck deck() {
        return new Deck(id, "aysle-cosm", "Aysle - Cosm Deck", DeckType.COSM, "aysle", "Aysle", 20, List.of(
                new DeckCard("01", "deck-core", 1),
                new DeckCard("11", "deck-aysle", 2)));
    }

    @Test
    void reportsDeckAsItsCatalogArea() {
        assertThat(deck().catalogArea()).isEqualTo(CatalogArea.DECK);
    }

    @Test
    void usesTheSlugAsItsSlugSeedSoTheReaderSlugIsStable() {
        assertThat(deck().slugSeed()).isEqualTo("aysle-cosm");
        assertThat(deck().slug()).isEqualTo("aysle-cosm");
    }

    @Test
    void cosmSlugsContainsOnlyItsSingleCosm() {
        assertThat(deck().cosmSlugs()).containsExactly("aysle");
    }

    @Test
    void productCodexIdsAreTheDistinctSourcePublicationsOfItsCards() {
        assertThat(deck().productCodexIds()).containsExactlyInAnyOrder("deck-core", "deck-aysle");
    }

    @Test
    void cardCountReflectsWhicheverCardsThisInstanceCurrentlyCarries() {
        assertThat(deck().cardCount()).isEqualTo(2);
        assertThat(deck().withCards(List.of()).cardCount()).isZero();
    }

    @Test
    void requiresNonNullMandatoryFields() {
        assertThatThrownBy(() -> new Deck(null, "s", "n", DeckType.COSM, "c", "C", 0, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Deck(id, "s", "n", null, "c", "C", 0, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Deck(id, "s", "n", DeckType.COSM, null, "C", 0, List.of()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void nullCardsNormalizeToAnEmptyList() {
        assertThat(new Deck(id, "s", "n", DeckType.COSM, "c", "C", 0, null).cards()).isEmpty();
    }
}
