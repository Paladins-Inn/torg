/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Mission;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading missions. Published missions are public; unpublished ones only {@code ORGA}, {@code JUDGE},
 * and {@code ADMIN} see ({@link MissionVisibility}). Deleted missions follow ADR-007 ({@link DeletedEntries}).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface MissionQuery {
    /**
     * Loads one mission by its id; the stored mission determines the factions (ADR-043). A request may name a
     * faction: then a mission that is not assigned to it looks exactly like a missing one.
     *
     * @param id               the id of the mission.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted mission is returned too.
     * @param caller           the reader.
     * @return the mission; empty if it does not exist, is not assigned to the named faction, is deleted, or the caller
     *         may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted missions and the caller may not see them.
     */
    Optional<Mission> findByIdForRequest(UUID id, String requestedFaction, boolean includeDeleted,
                                         OperativeCaller caller);

    /**
     * Pages the missions of a faction that the caller may see, the latest start first.
     *
     * @param faction the faction (tenant) slug.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader.
     * @return a page of the missions assigned to the faction.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the request asks for deleted missions and the caller may not see them.
     */
    Page<Mission> search(String faction, MissionFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * Lists the missions that a briefing of the faction may choose at a date: the active missions of the faction that
     * the caller may see and that have not ended at the date ({@link Mission#hasEndedAt}), the latest start first.
     * The UI and the REST API offer exactly these missions, and the briefing use cases accept only them.
     *
     * @param faction the faction (tenant) slug.
     * @param date    the date of the briefing; {@code null} for now.
     * @param caller  the reader.
     * @return the selectable missions.
     * @throws UnknownFactionException if the faction is not known.
     */
    List<Mission> selectableForBriefing(String faction, OffsetDateTime date, OperativeCaller caller);

    /**
     * Prepares a new, not yet persisted mission (e.g. for an input form): assigned to the faction, starting now, with
     * the default period.
     *
     * @param faction the faction (tenant) slug; {@code null} for none.
     * @return the draft of the mission.
     */
    Mission newMission(String faction);
}
