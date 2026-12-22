/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link BriefingPersistencePort}: the briefings and their teams.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaBriefingPersistenceAdapter implements BriefingPersistencePort {
    private static final Sort EARLIEST_FIRST = Sort.by("date").and(Sort.by("id"));
    private static final Sort LATEST_FIRST = Sort.by(Sort.Direction.DESC, "date").and(Sort.by("id"));

    private final BriefingRepository repository;
    private final BriefingEntityMapper mapper;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaBriefingPersistenceAdapter(
            final BriefingRepository repository,
            final BriefingEntityMapper mapper,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<Briefing> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Page<Briefing> search(final String faction, final BriefingFilter filter, final UUID viewer,
                                 final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.briefings(faction, filter, viewer),
                CampaignPersistenceSupport.pageable(request, EARLIEST_FIRST)), request, mapper::toDomain);
    }

    @Override
    public Page<Briefing> findByParticipant(final UUID operative, final boolean includeDeleted, final UUID viewer,
                                            final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.briefingsOf(operative, includeDeleted, viewer),
                CampaignPersistenceSupport.pageable(request, LATEST_FIRST)), request, mapper::toDomain);
    }

    @Override
    public List<Briefing> findByMission(final UUID mission, final String faction, final UUID viewer) {
        return repository.findAll(CampaignSpecifications.briefingsOfMission(mission, faction, viewer), EARLIEST_FIRST)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public Briefing save(final Briefing model, final HistoryEntry entry) {
        // One transaction: the object and the entry of its change are stored together or not at all (ADR-053).
        Briefing result = mapper.toDomain(CampaignPersistenceSupport.store(model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved briefing. id={}", result.getId());
        history.append(entry);
        return result;
    }
}
