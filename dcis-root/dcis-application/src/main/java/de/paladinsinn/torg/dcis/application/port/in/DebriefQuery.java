/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Debrief;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading debriefs ({@link BriefingVisibility#canReadDebrief}). A debrief belongs to the faction of its
 * briefing (ADR-043). A debrief that the caller may not see looks exactly like a missing one. Deleted debriefs follow
 * ADR-007 ({@link DeletedEntries}).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface DebriefQuery {
    /**
     * @param id               the id of the debrief.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted debrief is returned too.
     * @param caller           the reader.
     * @return the debrief; empty if it does not exist, its briefing belongs to another or an unknown faction, it is
     *         deleted, or the caller may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted debriefs and the caller may not see them.
     */
    Optional<Debrief> findByIdForRequest(UUID id, String requestedFaction, boolean includeDeleted,
                                         OperativeCaller caller);

    /**
     * @param briefing         the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the reader.
     * @return the active debrief of the briefing; empty if there is none or the caller may not see it.
     */
    Optional<Debrief> findByBriefing(UUID briefing, String requestedFaction, OperativeCaller caller);

    /**
     * Pages the debriefs of the briefings of a faction that the caller may see, the newest first.
     * The debriefs of the list are not filtered by {@link BriefingVisibility#canReadRating}: a list MUST NOT show their
     * personal ratings (team entries); the detail of a debrief comes from {@link #findByIdForRequest}.
     *
     * @param faction the faction (tenant) slug.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader; must be signed in.
     * @return a page of the debriefs.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or the request asks for deleted debriefs and
     *                                        the caller may not see them.
     */
    Page<Debrief> search(String faction, DebriefFilter filter, PageRequest request, OperativeCaller caller);
}
