/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import java.util.SortedSet;

/**
 * The outcome of {@link DeckAccessPolicy#decide} for one caller and one deck (ADR-032).
 *
 * <p>Mirrors {@code EntryAccess}'s shape for product-bound entries, but a deck cannot reuse that
 * type: its canonical teaser carries a non-null {@code EntityType}, which a deck -- not a
 * {@code ProductBoundEntry} -- does not have.
 */
public sealed interface DeckAccess permits DeckAccess.Granted, DeckAccess.Teaser, DeckAccess.Absent {

    /**
     * The caller owns at least one of the deck's source publications.
     *
     * @param ownedView      the deck, with its cards filtered to only the owned source publications
     * @param ownedProducts  the sorted source publications the caller owns
     * @param lockedProducts the sorted source publications the caller does not own
     */
    record Granted(Deck ownedView, SortedSet<String> ownedProducts, SortedSet<String> lockedProducts)
            implements DeckAccess {
    }

    /**
     * The deck exists but the caller owns none of its source publications.
     *
     * @param deck             the full, unfiltered deck (never exposed to the caller)
     * @param requiredProducts the sorted source publications that would unlock the deck
     */
    record Teaser(Deck deck, SortedSet<String> requiredProducts) implements DeckAccess {
    }

    /**
     * The deck does not exist, or has no source publication assigned (fail-closed).
     */
    record Absent() implements DeckAccess {
    }
}
