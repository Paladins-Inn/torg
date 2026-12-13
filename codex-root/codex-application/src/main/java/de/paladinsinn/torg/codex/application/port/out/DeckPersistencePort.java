/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.deck.Deck;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port for reading decks from persistence (ADR-032).
 *
 * <p>Deliberately not {@code CatalogPersistencePort<Deck>}: a deck is not a
 * {@code ProductBoundEntry}, and reusing the shared port would let {@code DeckCatalogService}
 * depend directly on catalog persistence, which {@code CatalogDrmArchitectureTest} (A1) confines to
 * the approved consumers. This port keeps deck persistence equally confined, just under its own
 * name.
 */
public interface DeckPersistencePort {

    List<Deck> findAll();

    Optional<Deck> findById(UUID id);

    Optional<Deck> findBySlug(String slug);
}
