/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * One deck a publication contributes cards to, shown on the publication's detail page regardless
 * of the viewing reader's ownership (ADR-032). Carries no card art or card codes.
 *
 * @param deckSlug   the deck's slug
 * @param deckName   the deck's display name
 * @param detailPath the deck's detail page URL
 * @param cardCount  the number of cards this publication contributes to the deck
 */
public record PublicationDeckLinkViewModel(String deckSlug, String deckName, String detailPath, int cardCount) {
}
