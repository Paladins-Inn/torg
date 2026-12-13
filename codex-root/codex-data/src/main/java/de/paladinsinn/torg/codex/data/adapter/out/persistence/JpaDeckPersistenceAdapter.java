/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.DeckPersistencePort;
import de.paladinsinn.torg.codex.data.mapper.DeckEntityMapper;
import de.paladinsinn.torg.codex.data.repository.DeckRepository;
import de.paladinsinn.torg.codex.domain.deck.Deck;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound persistence adapter exposing {@link Deck} domain models backed by the {@code Deck} JPA
 * entity via {@link DeckEntityMapper} (ADR-032).
 */
public final class JpaDeckPersistenceAdapter implements DeckPersistencePort {

    private final DeckRepository repository;
    private final DeckEntityMapper mapper;

    public JpaDeckPersistenceAdapter(final DeckRepository repository, final DeckEntityMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public List<Deck> findAll() {
        return repository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public Optional<Deck> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Deck> findBySlug(final String slug) {
        return repository.findBySlug(slug).map(mapper::toDomain);
    }
}
