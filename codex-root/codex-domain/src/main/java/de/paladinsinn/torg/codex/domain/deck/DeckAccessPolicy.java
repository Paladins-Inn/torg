/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import de.paladinsinn.torg.codex.domain.access.OwnedProducts;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * The pure, stateless deck-ownership access rule (ADR-032).
 *
 * <p>Mirrors {@code CatalogAccessPolicy}'s shape without reusing it: a deck's source publications
 * are evaluated individually rather than as a single all-or-nothing product assignment, so the
 * caller may be granted a deck that is only partially owned, with its cards filtered to the owned
 * source publications.
 *
 * <p>Evaluated in this order: a deck with no (non-blank) source publication is {@code Absent}
 * (fail-closed, consistent with {@code AccessDecision#UNASSIGNED}); a deck with at least one owned
 * source publication is {@code Granted}, carrying a copy whose cards are filtered to only the owned
 * publications; otherwise the decision is {@code Teaser}.
 */
public final class DeckAccessPolicy {

    /**
     * Decides whether, and how much of, the given deck the owner of the given products may access.
     *
     * @param deck  the deck
     * @param owned the caller's effective owned products
     * @return the access decision
     */
    public DeckAccess decide(final Deck deck, final OwnedProducts owned) {
        Objects.requireNonNull(deck, "deck");
        Objects.requireNonNull(owned, "owned");

        Set<String> sourceProducts = deck.productCodexIds();
        if (sourceProducts.isEmpty()) {
            return new DeckAccess.Absent();
        }

        SortedSet<String> allSources = new TreeSet<>(sourceProducts);
        if (!owned.ownsAnyOf(sourceProducts)) {
            return new DeckAccess.Teaser(deck, allSources);
        }

        SortedSet<String> ownedProducts = new TreeSet<>();
        SortedSet<String> lockedProducts = new TreeSet<>();
        for (String product : allSources) {
            if (owned.codexIds().contains(product)) {
                ownedProducts.add(product);
            } else {
                lockedProducts.add(product);
            }
        }

        List<DeckCard> ownedCards = deck.cards().stream()
                .filter(card -> ownedProducts.contains(card.publicationCodexId()))
                .toList();

        return new DeckAccess.Granted(deck.withCards(ownedCards), ownedProducts, lockedProducts);
    }
}
