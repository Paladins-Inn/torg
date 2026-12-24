/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeSpecifications;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link OperativePersistencePort}.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaOperativePersistenceAdapter implements OperativePersistencePort {
    /** The unique constraint of owner and name (2026-12-21-013-contract). */
    private static final String NAME_CONSTRAINT = "dcis_operative_owner_name_uk";

    @NonNull
    private final OperativeRepository repository;
    @NonNull
    private final OperativeEntityMapper mapper;
    @NonNull
    private final HistoryPersistencePort history;

    @Override
    public Optional<Operative> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public boolean existsByOwnerAndName(final UUID owner, final String name, final UUID self) {
        return self == null ? repository.existsByOwnerAndName(owner, name)
                : repository.existsByOwnerAndNameAndIdNot(owner, name, self);
    }

    private static boolean isNameConflict(final DataIntegrityViolationException conflict) {
        for (Throwable cause = conflict; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violated
                    && NAME_CONSTRAINT.equalsIgnoreCase(violated.getConstraintName())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<Operative> findByIds(final Collection<UUID> ids) {
        return repository.findAllById(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<Operative> findByOwner(final UUID owner) {
        return repository.findByOwner(owner).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Page<Operative> findByOwner(final UUID owner, final PageRequest request) {
        return toPage(repository.findByOwner(owner, toPageable(request)), request);
    }

    @Override
    public Page<Operative> findByOwner(final String faction, final UUID owner, final PageRequest request) {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(
                request.page(), request.size(), Sort.by("name").and(Sort.by("id")));
        return toPage(repository.findByFactionSlugAndOwnerAndDeletedIsNull(faction, owner, pageable), request);
    }

    @Override
    public Page<Operative> findAll(final PageRequest request) {
        return toPage(repository.findAll(toPageable(request)), request);
    }

    @Override
    public Page<Operative> search(final String faction, final OperativeFilter filter, final PageRequest request) {
        Pageable pageable = org.springframework.data.domain.PageRequest.of(
                request.page(), request.size(), Sort.by("name").and(Sort.by("id")));
        return toPage(repository.findAll(OperativeSpecifications.matching(faction, filter), pageable), request);
    }

    @Override
    @Transactional
    public Operative save(final Operative operative) {
        Optional<de.paladinsinn.torg.dcis.data.model.Operative> existing =
                Optional.ofNullable(operative.getId()).flatMap(repository::findById);

        de.paladinsinn.torg.dcis.data.model.Operative entity;
        if (existing.isPresent()) {
            entity = existing.get();
            // Optimistic locking (to-do 37): the operative carries the version it was read with. A stored operative
            // with another version was changed by another user in the meantime; the old state must not overwrite it.
            if (operative.getVersion() != null && !operative.getVersion().equals(entity.getVersion())) {
                log.info("Operative not saved: changed by another user. id={}, expected={}, actual={}",
                        entity.getId(), operative.getVersion(), entity.getVersion());
                throw new ConcurrentChangeException(HistoryOwnerType.OPERATIVE, entity.getId(),
                        operative.getVersion(), entity.getVersion());
            }
            mapper.update(operative, entity);
            log.debug("Updating operative. id={}", entity.getId());
        } else {
            entity = mapper.toEntity(operative);
            log.debug("Creating operative. id={}", entity.getId());
        }

        try {
            return mapper.toDomain(repository.saveAndFlush(entity));
        } catch (ObjectOptimisticLockingFailureException changed) {
            // Another transaction committed a change after the entity was read in this one (@Version of DcisEntity).
            log.info("Operative not saved: changed by another user while saving. id={}", entity.getId());
            throw new ConcurrentChangeException(HistoryOwnerType.OPERATIVE, entity.getId(), operative.getVersion(),
                    null);
        } catch (DataIntegrityViolationException conflict) {
            if (!isNameConflict(conflict)) {
                throw conflict;
            }
            // Safety net for a race: the use case checked the name before, but another change was faster.
            log.info("Operative not saved: name taken. id={}", entity.getId());
            throw InvalidOperativeException.of(List.of(Violation.of("name", Violation.NAME_TAKEN)));
        }
    }

    @Override
    @Transactional
    public Operative save(final Operative operative, final HistoryEntry entry) {
        // One transaction: the operative and the entry of its change are stored together or not at all (ADR-053).
        Operative saved = save(operative);
        history.append(entry);
        return saved;
    }

    @Override
    @Transactional
    public Operative pseudonymize(
            final Operative operative, final HistoryEntry entry, final HistoryPseudonymization pseudonymization) {
        // One transaction: the entries of the former owner lose their creator together with the operative (ADR-053).
        history.pseudonymize(pseudonymization);
        return save(operative, entry);
    }

    @Override
    @Transactional
    public void deleteById(final UUID id) {
        repository.deleteById(id);
    }

    private static Pageable toPageable(final PageRequest request) {
        return org.springframework.data.domain.PageRequest.of(request.page(), request.size());
    }

    private Page<Operative> toPage(
            final org.springframework.data.domain.Page<de.paladinsinn.torg.dcis.data.model.Operative> page,
            final PageRequest request
    ) {
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(),
                request.page(), request.size(), page.getTotalElements());
    }
}
