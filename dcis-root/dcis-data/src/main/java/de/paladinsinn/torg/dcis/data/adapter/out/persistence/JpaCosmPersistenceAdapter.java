/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.CosmEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CosmRepository;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Stores the cosms with JPA (ADR-043). */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaCosmPersistenceAdapter implements CosmPersistencePort {
    @NonNull
    private final CosmRepository repository;
    @NonNull
    private final CosmEntityMapper mapper;

    @Override
    public Optional<Cosm> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Cosm> findBySlug(final String slug) {
        return repository.findBySlug(slug).map(mapper::toDomain);
    }

    @Override
    public List<Cosm> findAll() {
        return repository.findAll(Sort.by("name", "slug")).stream().map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public Cosm save(final Cosm cosm) {
        var entity = repository.findById(cosm.id()).orElseGet(de.paladinsinn.torg.dcis.data.model.Cosm::new);
        mapper.update(cosm, entity);
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
