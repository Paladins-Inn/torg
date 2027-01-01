/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.Report;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link ReportPersistencePort}: the reports and their operatives.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaReportPersistenceAdapter implements ReportPersistencePort {
    private static final Sort LATEST_FIRST = CampaignPersistenceSupport.latestCed().and(Sort.by(Sort.Direction.DESC, "date")).and(Sort.by("id"));

    @NonNull
    private final ReportRepository repository;
    @NonNull
    private final ReportEntityMapper mapper;

    @Override
    public Optional<Report> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Report> findByIds(final Collection<UUID> ids) {
        return repository.findAllById(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Page<Report> search(final String faction, final ReportFilter filter, final UUID viewer,
                               final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.reports(faction, filter, viewer),
                CampaignPersistenceSupport.pageable(request, LATEST_FIRST)), request, mapper::toDomain);
    }

    @Override
    public Page<Report> findByParticipant(final UUID operative, final boolean includeDeleted, final UUID viewer,
                                          final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.reportsOf(operative, includeDeleted, viewer),
                CampaignPersistenceSupport.pageable(request, LATEST_FIRST)), request, mapper::toDomain);
    }

    @Override
    public Page<Report> findByNote(final UUID note, final boolean includeDeleted, final UUID viewer,
                                   final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.reportsOfNote(note, includeDeleted, viewer),
                CampaignPersistenceSupport.pageable(request, LATEST_FIRST)), request, mapper::toDomain);
    }

    @Override
    @Transactional
    public Report save(final Report model) {
        Report result = mapper.toDomain(CampaignPersistenceSupport.store(HistoryOwnerType.REPORT,
                model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved report. id={}", result.getId());
        return result;
    }
}
