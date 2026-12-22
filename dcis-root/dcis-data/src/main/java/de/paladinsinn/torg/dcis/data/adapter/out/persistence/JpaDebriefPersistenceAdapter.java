/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link DebriefPersistencePort}: the debriefs and the debriefs of their operatives.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaDebriefPersistenceAdapter implements DebriefPersistencePort {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "created").and(Sort.by("id"));

    private final DebriefRepository repository;
    private final DebriefEntityMapper mapper;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaDebriefPersistenceAdapter(
            final DebriefRepository repository,
            final DebriefEntityMapper mapper,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<Debrief> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Debrief> findByBriefing(final UUID briefing) {
        return repository.findByBriefing(briefing).map(mapper::toDomain);
    }

    @Override
    public List<Debrief> findByBriefings(final Collection<UUID> briefings) {
        return repository.findByBriefingIn(briefings).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Page<Debrief> search(final String faction, final DebriefFilter filter, final UUID viewer,
                                final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.debriefs(faction, filter, viewer),
                CampaignPersistenceSupport.pageable(request, NEWEST_FIRST)), request, mapper::toDomain);
    }

    @Override
    @Transactional
    public Debrief save(final Debrief model, final HistoryEntry entry) {
        // One transaction: the object and the entry of its change are stored together or not at all (ADR-053).
        Debrief result = mapper.toDomain(CampaignPersistenceSupport.store(model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved debrief. id={}", result.getId());
        history.append(entry);
        return result;
    }
}
