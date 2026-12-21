/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link FactionPersistencePort} (ADR-043).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaFactionPersistenceAdapter implements FactionPersistencePort {
    private static final Sort BY_SLUG = Sort.by("slug");

    private final FactionRepository repository;
    private final FactionEntityMapper mapper;
    private final OperativeRepository operatives;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository of the factions.
     * @param mapper     the entity mapper.
     * @param operatives the Spring Data repository of the operatives, to count the operatives of a faction.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaFactionPersistenceAdapter(
            final FactionRepository repository,
            final FactionEntityMapper mapper,
            final OperativeRepository operatives,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.operatives = Objects.requireNonNull(operatives, "operatives");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<Faction> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Faction> findBySlug(final String slug) {
        return repository.findBySlug(slug).map(mapper::toDomain);
    }

    @Override
    public List<Faction> findAllActive() {
        return repository.findByDeletedIsNull(BY_SLUG).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Page<Faction> findAllActive(final PageRequest request) {
        org.springframework.data.domain.Page<de.paladinsinn.torg.dcis.data.model.Faction> page =
                repository.findByDeletedIsNull(
                        org.springframework.data.domain.PageRequest.of(request.page(), request.size(), BY_SLUG));
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(),
                request.page(), request.size(), page.getTotalElements());
    }

    @Override
    public boolean slugExists(final String slug) {
        return repository.existsBySlug(slug);
    }

    @Override
    public long countActiveOperatives(final String slug) {
        return operatives.countByFactionSlugAndDeletedIsNull(slug);
    }

    @Override
    @Transactional
    public Faction save(final Faction faction, final HistoryEntry entry) {
        // One transaction: the faction and the entry of its change are stored together or not at all (ADR-053).
        Optional<de.paladinsinn.torg.dcis.data.model.Faction> existing =
                Optional.ofNullable(faction.getId()).flatMap(repository::findById);

        de.paladinsinn.torg.dcis.data.model.Faction entity;
        if (existing.isPresent()) {
            entity = existing.get();
            mapper.update(faction, entity);
            log.debug("Updating faction. id={}, slug={}", entity.getId(), entity.getSlug());
        } else {
            entity = mapper.toEntity(faction);
            log.debug("Creating faction. id={}, slug={}", entity.getId(), entity.getSlug());
        }

        Faction result = mapper.toDomain(repository.saveAndFlush(entity));
        history.append(entry);
        return result;
    }
}
