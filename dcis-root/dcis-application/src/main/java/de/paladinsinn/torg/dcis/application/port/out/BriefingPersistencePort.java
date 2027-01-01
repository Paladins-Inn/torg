/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.domain.model.Briefing;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the briefings and their teams.
 *
 * <p>The search methods take a viewer: {@code null} returns every matching briefing; the id of a user profile returns
 * only the briefings the user commands, the briefings of published missions, and the briefings that an operative of
 * the user is registered for without being declined (BriefingVisibility).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface BriefingPersistencePort {
    /**
     * @param id the id of the briefing.
     * @return the briefing with its team, deleted ones included, if it exists.
     */
    Optional<Briefing> findById(UUID id);

    /**
     * @param ids the ids of the wanted entries.
     * @return the stored entries with these ids, deleted ones included; unknown ids are absent.
     */
    List<Briefing> findByIds(Collection<UUID> ids);

    /**
     * @param faction the faction (tenant) slug; always applied.
     * @param filter  the search criteria.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @param request the requested page.
     * @return a page of the matching briefings, the earliest date first, then by id.
     */
    Page<Briefing> search(String faction, BriefingFilter filter, UUID viewer, PageRequest request);

    /**
     * The briefings anybody may see, for the bulletin board: the briefings of published missions that are not deleted.
     *
     * @param faction the faction (tenant) slug; always applied.
     * @param filter  the search criteria; deleted briefings are never returned, whatever the filter asks for.
     * @param request the requested page.
     * @return a page of the matching briefings of published missions, the earliest date first, then by id.
     */
    Page<Briefing> searchOfPublishedMissions(String faction, BriefingFilter filter, PageRequest request);

    /**
     * @param operative      the id of the operative.
     * @param includeDeleted whether deleted briefings are returned too.
     * @param viewer         the user profile the result is restricted to; {@code null} for no restriction.
     * @param request        the requested page.
     * @return a page of the briefings the operative is registered for, of every faction, the latest date first, then
     *         by id.
     */
    Page<Briefing> findByParticipant(UUID operative, boolean includeDeleted, UUID viewer, PageRequest request);

    /**
     * @param mission the id of the mission.
     * @param faction the faction (tenant) slug; always applied.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @return the active briefings of the mission in the faction, the earliest date first, then by id.
     */
    List<Briefing> findByMission(UUID mission, String faction, UUID viewer);

    /**
     * Stores the briefing with its team. The use case publishes its domain event afterwards;
     * the central history recorder writes the history entries after the commit (ADR-053).
     *
     * @param briefing the briefing to create or update.
     * @return the persisted briefing.
     */
    Briefing save(Briefing briefing);
}
