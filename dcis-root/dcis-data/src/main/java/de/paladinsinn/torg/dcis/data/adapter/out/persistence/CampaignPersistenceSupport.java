/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.data.model.DcisEntity;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Shared steps of the persistence adapters of missions, briefings, debriefs, reports, and notes to operatives: paging
 * and the save of a new or an existing entity.
 */
final class CampaignPersistenceSupport {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private CampaignPersistenceSupport() {
    }

    /**
     * @return the latest Core Earth Date (ADR-062) first; objects without one last.
     */
    static Sort latestCed() {
        return Sort.by(Sort.Order.desc("ced").nullsLast());
    }

    /**
     * @param request the page of the port.
     * @param sort    the order.
     * @return the page of Spring Data.
     */
    static org.springframework.data.domain.Pageable pageable(final PageRequest request, final Sort sort) {
        return org.springframework.data.domain.PageRequest.of(request.page(), request.size(), sort);
    }

    /**
     * @param page    the page of Spring Data.
     * @param request the page of the port.
     * @param mapper  the conversion into the domain model.
     * @param <E>     the entity type.
     * @param <D>     the domain type.
     * @return the page of the port.
     */
    static <E, D> Page<D> page(final org.springframework.data.domain.Page<E> page, final PageRequest request,
                               final Function<E, D> mapper) {
        return new Page<>(page.getContent().stream().map(mapper).toList(), request.page(), request.size(),
                page.getTotalElements());
    }

    /**
     * Updates the stored entity with the domain state or creates a new one, and flushes it.
     *
     * @param type       the kind of the domain object.
     * @param id         the id of the domain object; {@code null} for a new one.
     * @param repository the repository.
     * @param create     the conversion of the domain object into a new entity.
     * @param update     the transfer of the domain object into the stored entity.
     * @param <E>        the entity type.
     * @return the stored entity.
     * @throws ConcurrentChangeException if somebody else saved the entity at the same moment.
     */
    static <E extends DcisEntity> E store(final HistoryOwnerType type, final UUID id,
                                          final JpaRepository<E, UUID> repository, final Supplier<E> create, final Consumer<E> update) {
        Optional<E> existing = Optional.ofNullable(id).flatMap(repository::findById);
        E entity;
        if (existing.isPresent()) {
            entity = existing.get();
            update.accept(entity);
        } else {
            entity = create.get();
        }
        try {
            return repository.saveAndFlush(entity);
        } catch (ObjectOptimisticLockingFailureException changed) {
            // Another transaction committed a change after the entity was read in this one (@Version of DcisEntity).
            throw new ConcurrentChangeException(type, id);
        }
    }
}
