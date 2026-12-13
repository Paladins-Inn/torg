/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.deck.DeckType;

/**
 * The fact that a publication supplies cards to a deck, shown on that publication's detail page
 * regardless of the viewing reader's ownership (ADR-032). Carries no card art or card codes.
 *
 * @param deckSlug  the deck's slug
 * @param deckName  the deck's display name
 * @param type      the deck type (used to group contributions on the publication page)
 * @param cardCount the number of cards this publication contributes to the deck
 */
public record PublicationDeckContribution(String deckSlug, String deckName, DeckType type, int cardCount) {
}
