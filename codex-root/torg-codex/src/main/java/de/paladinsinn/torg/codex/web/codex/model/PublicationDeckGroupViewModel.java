/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import java.util.List;

/**
 * One deck-type group of a publication's deck contributions (ADR-032), e.g. all cosm decks it
 * contributes to, rendered separately from all drama decks it contributes to.
 *
 * @param typeLabel the deck type's display name
 * @param decks     the publication's contributing decks of this type
 */
public record PublicationDeckGroupViewModel(String typeLabel, List<PublicationDeckLinkViewModel> decks) {
}
