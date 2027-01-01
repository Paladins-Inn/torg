/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the reports and their teams.
 *
 * <p>The search methods take a viewer: {@code null} returns every matching report; the id of a user profile returns
 * only the reports the user commands and the reports that an operative of the user has a confirmed registration for
 * (ReportVisibility).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface ReportPersistencePort {
    /**
     * @param id the id of the report.
     * @return the report with its team, deleted ones included, if it exists.
     */
    Optional<Report> findById(UUID id);

    /**
     * @param ids the ids of the wanted entries.
     * @return the stored entries with these ids, deleted ones included; unknown ids are absent.
     */
    List<Report> findByIds(Collection<UUID> ids);

    /**
     * @param faction the faction (tenant) slug; always applied.
     * @param filter  the search criteria.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @param request the requested page.
     * @return a page of the matching reports, the latest date first, then by id.
     */
    Page<Report> search(String faction, ReportFilter filter, UUID viewer, PageRequest request);

    /**
     * @param operative      the id of the operative.
     * @param includeDeleted whether deleted reports are returned too.
     * @param viewer         the user profile the result is restricted to; {@code null} for no restriction.
     * @param request        the requested page.
     * @return a page of the reports the operative is registered for, of every faction, the latest date first, then by
     *         id.
     */
    Page<Report> findByParticipant(UUID operative, boolean includeDeleted, UUID viewer, PageRequest request);

    /**
     * @param note           the id of the note to operatives.
     * @param includeDeleted whether deleted reports are returned too.
     * @param viewer         the user profile the result is restricted to; {@code null} for no restriction.
     * @param request        the requested page.
     * @return a page of the reports that answer the note, of every faction, the latest date first, then by id.
     */
    Page<Report> findByNote(UUID note, boolean includeDeleted, UUID viewer, PageRequest request);

    /**
     * Stores the report with its team. The use case publishes its domain event afterwards;
     * the central history recorder writes the history entries after the commit (ADR-053).
     *
     * @param report the report to create or update.
     * @return the persisted report.
     */
    Report save(Report report);
}
