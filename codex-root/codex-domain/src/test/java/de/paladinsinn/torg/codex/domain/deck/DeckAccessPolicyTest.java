/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeckAccessPolicyTest {

    private final DeckAccessPolicy policy = new DeckAccessPolicy();
    private final UUID id = UUID.fromString("12345678-1234-1234-1234-1234567890ab");

    private Deck threePublicationDeck() {
        return new Deck(id, "aysle-cosm", "Aysle - Cosm Deck", DeckType.COSM, "aysle", "Aysle", 20, List.of(
                new DeckCard("01", "deck-core", 1),
                new DeckCard("02", "deck-core", 2),
                new DeckCard("11", "deck-aysle", 11),
                new DeckCard("12", "deck-aysle", 12),
                new DeckCard("IE-AY01", "infiniverse-jay-rutley-booster-aysle", 21)));
    }

    @Test
    void deckWithNoSourcePublicationIsAbsent() {
        Deck deck = new Deck(id, "injury", "Injury Deck", DeckType.INJURY, "universal", "Universal", 10, List.of());
        assertThat(policy.decide(deck, OwnedProducts.anonymous())).isEqualTo(new DeckAccess.Absent());
    }

    @Test
    void readerOwningNoneOfTheSourcePublicationsGetsATeaserWithAllRequiredProducts() {
        DeckAccess access = policy.decide(threePublicationDeck(), OwnedProducts.anonymous());
        assertThat(access).isInstanceOfSatisfying(DeckAccess.Teaser.class, teaser ->
                assertThat(teaser.requiredProducts())
                        .containsExactly("deck-aysle", "deck-core", "infiniverse-jay-rutley-booster-aysle"));
    }

    @Test
    void readerOwningOneOfThreeSourcePublicationsIsGrantedOnlyThoseCardsWithTheOthersLocked() {
        DeckAccess access = policy.decide(threePublicationDeck(), OwnedProducts.of(Set.of("deck-core")));
        assertThat(access).isInstanceOfSatisfying(DeckAccess.Granted.class, granted -> {
            assertThat(granted.ownedProducts()).containsExactly("deck-core");
            assertThat(granted.lockedProducts()).containsExactly("deck-aysle", "infiniverse-jay-rutley-booster-aysle");
            assertThat(granted.ownedView().cards()).extracting(DeckCard::code).containsExactly("01", "02");
        });
    }

    @Test
    void readerOwningEveryPublicationIsGrantedTheWholeDeckWithNoLockedProducts() {
        DeckAccess access = policy.decide(threePublicationDeck(),
                OwnedProducts.of(Set.of("deck-core", "deck-aysle", "infiniverse-jay-rutley-booster-aysle")));
        assertThat(access).isInstanceOfSatisfying(DeckAccess.Granted.class, granted -> {
            assertThat(granted.lockedProducts()).isEmpty();
            assertThat(granted.ownedView().cards()).hasSize(5);
        });
    }

    @Test
    void freeTierAloneIsNotEnoughToUnlockAPaidDeck() {
        DeckAccess access = policy.decide(threePublicationDeck(), OwnedProducts.anonymous());
        assertThat(access).isInstanceOf(DeckAccess.Teaser.class);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatThrownBy(() -> policy.decide(null, OwnedProducts.anonymous()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("deck");
        assertThatThrownBy(() -> policy.decide(threePublicationDeck(), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("owned");
    }
}
