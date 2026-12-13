/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A physical card deck, composed of cards drawn from one or more source publications (ADR-032).
 *
 * <p>Deliberately does not implement {@code ProductBoundEntry}: a deck's ownership is not a single
 * all-or-nothing grant over one {@code EntityType}, but the union of the ownership of its several
 * source publications, each of which unlocks a different subset of the deck's cards. See
 * {@link DeckAccessPolicy}.
 *
 * @param id          the stable identifier
 * @param slug        the stable reader-facing slug (used as the persisted slug seed)
 * @param name        the display name (e.g. {@code "Aysle - Cosm Deck"})
 * @param type        the deck type
 * @param cosmSlug    the cosm this deck is grouped under (never a product-bound cosm reference)
 * @param cosmName    the display name of {@code cosmSlug}, stored alongside it because the cosm
 *                    catalog data is proprietary and may be absent (see {@link #cosmSlugs()})
 * @param displayOrder the sort position within {@code cosmName}'s group on the deck list
 * @param cards       the deck's cards, across all of its source publications
 */
public record Deck(
        UUID id,
        String slug,
        String name,
        DeckType type,
        String cosmSlug,
        String cosmName,
        int displayOrder,
        List<DeckCard> cards) implements CatalogEntry {

    public Deck {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(slug, "slug");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(cosmSlug, "cosmSlug");
        cards = cards == null ? List.of() : List.copyOf(cards);
    }

    @Override
    public CatalogArea catalogArea() {
        return CatalogArea.DECK;
    }

    @Override
    public String slugSeed() {
        return slug;
    }

    @Override
    public Set<String> cosmSlugs() {
        return Set.of(cosmSlug);
    }

    @Override
    public Set<String> productCodexIds() {
        return cards.stream()
                .map(DeckCard::publicationCodexId)
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Returns the number of cards currently carried by this deck instance. When this instance is
     * the result of {@link DeckAccessPolicy#decide}, that is the number of cards the caller owns,
     * not the deck's full card count.
     *
     * @return the card count
     */
    public int cardCount() {
        return cards.size();
    }

    /**
     * Returns a copy of this deck with its cards replaced, used by {@link DeckAccessPolicy} to
     * build the caller's ownership-filtered view.
     *
     * @param newCards the replacement cards
     * @return the copy
     */
    public Deck withCards(final List<DeckCard> newCards) {
        return new Deck(id, slug, name, type, cosmSlug, cosmName, displayOrder, newCards);
    }
}
