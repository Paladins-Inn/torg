/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.codex.data.repository.FactionRepository;
import de.paladinsinn.torg.codex.domain.model.Faction;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound persistence adapter exposing {@link Faction} domain models backed by the
 * {@code Faction} JPA entity via {@link FactionEntityMapper}.
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaFactionPersistenceAdapter implements CatalogPersistencePort<Faction> {

    private final FactionRepository repository;
    private final FactionEntityMapper mapper;

    @Override
    public List<Faction> findAll() {
        return repository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public Optional<Faction> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Faction> findByCosm(String cosm) {
        return repository.findByCosm(cosm).stream().map(mapper::toDomain).toList();
    }
}
