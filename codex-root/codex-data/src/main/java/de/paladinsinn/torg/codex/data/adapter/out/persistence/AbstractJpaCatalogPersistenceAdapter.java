/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.data.model.TorgEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Read side of the persistence adapters of the lists and groups.
 *
 * @param <E> the entity type
 * @param <D> the domain type
 */
@Transactional(readOnly = true)
public abstract class AbstractJpaCatalogPersistenceAdapter<E extends TorgEntity, D>
        implements CatalogPersistencePort<D> {

    private final JpaRepository<E, UUID> repository;
    private final Function<E, D> toDomain;
    private final Function<String, List<E>> byCosm;

    /**
     * Creates the adapter.
     *
     * @param repository the repository of the entity
     * @param toDomain   maps an entity to its domain object
     * @param byCosm     reads the entities of a cosm
     */
    protected AbstractJpaCatalogPersistenceAdapter(final JpaRepository<E, UUID> repository,
                                                   final Function<E, D> toDomain,
                                                   final Function<String, List<E>> byCosm) {
        this.repository = repository;
        this.toDomain = toDomain;
        this.byCosm = byCosm;
    }

    @Override
    public List<D> findAll() {
        return repository.findAll().stream().map(toDomain).toList();
    }

    @Override
    public Optional<D> findById(final UUID id) {
        return repository.findById(id).map(toDomain);
    }

    @Override
    public List<D> findByCosm(final String cosm) {
        return byCosm.apply(cosm).stream().map(toDomain).toList();
    }
}
