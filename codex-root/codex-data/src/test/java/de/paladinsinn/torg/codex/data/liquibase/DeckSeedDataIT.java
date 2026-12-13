/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import de.paladinsinn.torg.codex.data.model.Deck;
import de.paladinsinn.torg.codex.data.model.DeckCardEmbeddable;
import de.paladinsinn.torg.codex.data.repository.DeckRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the committed {@code torg_deck.csv}/{@code torg_deck_card.csv} loaded via the
 * {@code 2026-12-12-002-migrate} changeset (ADR-032): 21 decks, 759 cards (41 source directories
 * minus one back image each), every card's publication known, and deck-wide card ordering is
 * gap-free and ascending.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class DeckSeedDataIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private DeckRepository deckRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void exactlyTwentyOneDecksAreLoaded() {
        assertThat(deckRepository.findAll()).hasSize(21);
    }

    @Test
    void exactlySevenHundredFiftyNineCardsAreLoadedAcrossAllDecks() {
        long total = deckRepository.findAll().stream().mapToLong(d -> d.getCards().size()).sum();
        assertThat(total).isEqualTo(759);
    }

    @Test
    void everyCardsPublicationExistsInTorgPublication() {
        List<String> knownPublications = jdbcTemplate.queryForList(
                "select codex_id from torg_publication", String.class);
        for (Deck deck : deckRepository.findAll()) {
            for (DeckCardEmbeddable card : deck.getCards()) {
                assertThat(knownPublications)
                        .as("publication of card %s in deck %s", card.getCardCode(), deck.getSlug())
                        .contains(card.getPublicationCodexId());
            }
        }
    }

    @Test
    void cardCodesAreUniqueWithinEachDeck() {
        for (Deck deck : deckRepository.findAll()) {
            List<String> codes = deck.getCards().stream().map(DeckCardEmbeddable::getCardCode).toList();
            assertThat(codes).as("deck %s", deck.getSlug()).doesNotHaveDuplicates();
        }
    }

    @Test
    void cardOrderIsGapFreeAndAscendingWithinEachDeck() {
        for (Deck deck : deckRepository.findAll()) {
            List<Integer> orders = deck.getCards().stream()
                    .map(DeckCardEmbeddable::getCardOrder)
                    .sorted()
                    .toList();
            List<Integer> expected = java.util.stream.IntStream.rangeClosed(1, orders.size()).boxed().toList();
            assertThat(orders).as("deck %s", deck.getSlug()).isEqualTo(expected);
        }
    }

    @Test
    void coreEarthDecksAreOrderedDestinyThenCosmThenDrama() {
        List<String> coreEarthDeckNames = deckRepository.findAll().stream()
                .filter(d -> "core-earth".equals(d.getCosmSlug()))
                .sorted(Comparator.comparingInt(Deck::getDisplayOrder))
                .map(Deck::getName)
                .toList();
        assertThat(coreEarthDeckNames).containsExactly(
                "Core Earth - Destiny Deck", "Core Earth - Cosm Deck", "Core Earth - Drama Deck");
    }
}
