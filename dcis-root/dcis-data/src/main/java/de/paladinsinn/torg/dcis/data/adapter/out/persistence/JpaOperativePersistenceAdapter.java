/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeSpecifications;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link OperativePersistencePort}.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaOperativePersistenceAdapter implements OperativePersistencePort {
    private final OperativeRepository repository;
    private final OperativeEntityMapper mapper;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaOperativePersistenceAdapter(
            final OperativeRepository repository,
            final OperativeEntityMapper mapper,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<Operative> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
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
            mapper.update(operative, entity);
            log.debug("Updating operative. id={}", entity.getId());
        } else {
            entity = mapper.toEntity(operative);
            log.debug("Creating operative. id={}", entity.getId());
        }

        return mapper.toDomain(repository.saveAndFlush(entity));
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
