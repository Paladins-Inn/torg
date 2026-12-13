/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;

import java.util.List;

/**
 * Driving port for reading decks (ADR-032), the deck-ownership analogue of
 * {@code RestrictedCatalogQuery} for the one catalog area that is gated without being a
 * {@code ProductBoundEntry}. Deliberately a distinct type from {@code CatalogQuery}/
 * {@code RestrictedCatalogQuery}, so {@code CatalogDrmArchitectureTest}'s bean-type scan (A6),
 * which is closed over those two interfaces, never has to know about decks.
 */
public interface DeckCatalogQuery {

    /**
     * Every deck the caller owns at least one source publication of, each filtered to only the
     * owned cards. Records a category-usage access, exactly once per call.
     *
     * @return the accessible decks
     */
    List<Deck> listDecks();

    /**
     * Same as {@link #listDecks()}, without recording usage -- used internally (facet/embedded
     * reference resolution) where the access itself is not the event to count.
     *
     * @return the accessible decks
     */
    List<Deck> peekDecks();

    /**
     * Resolves one deck by slug or UUID and decides the caller's access to it.
     *
     * @param slugOrId the deck's slug or UUID
     * @return the access outcome
     */
    DeckAccess findByIdentifier(String slugOrId);

    /**
     * The decks a publication contributes cards to, visible regardless of ownership (ADR-032).
     *
     * @param publicationCodexId the publication's codex id
     * @return the publication's deck contributions
     */
    List<PublicationDeckContribution> contributionsOf(String publicationCodexId);
}
