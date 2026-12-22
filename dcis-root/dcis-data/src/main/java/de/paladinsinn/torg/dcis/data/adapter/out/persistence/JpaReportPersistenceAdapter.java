/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link ReportPersistencePort}: the reports and their operatives.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaReportPersistenceAdapter implements ReportPersistencePort {
    private static final Sort LATEST_FIRST = Sort.by(Sort.Direction.DESC, "date").and(Sort.by("id"));

    private final ReportRepository repository;
    private final ReportEntityMapper mapper;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaReportPersistenceAdapter(
            final ReportRepository repository,
            final ReportEntityMapper mapper,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<Report> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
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
    public Report save(final Report model, final HistoryEntry entry) {
        // One transaction: the object and the entry of its change are stored together or not at all (ADR-053).
        Report result = mapper.toDomain(CampaignPersistenceSupport.store(model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved report. id={}", result.getId());
        history.append(entry);
        return result;
    }
}
