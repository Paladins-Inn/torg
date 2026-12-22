/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the debriefs and the debriefs of the operatives.
 *
 * <p>The search takes a viewer: {@code null} returns every matching debrief; the id of a user profile returns only
 * the debriefs of the briefings the user commands and of the briefings that an operative of the user has a confirmed
 * registration for (BriefingVisibility).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface DebriefPersistencePort {
    /**
     * @param id the id of the debrief.
     * @return the debrief with its team, deleted ones included, if it exists.
     */
    Optional<Debrief> findById(UUID id);

    /**
     * @param briefing the id of the briefing.
     * @return the debrief of the briefing, deleted ones included, if there is one.
     */
    Optional<Debrief> findByBriefing(UUID briefing);

    /**
     * @param briefings the ids of the briefings.
     * @return the debriefs of these briefings, deleted ones included, in no particular order.
     */
    List<Debrief> findByBriefings(Collection<UUID> briefings);

    /**
     * @param faction the faction (tenant) slug of the briefings; always applied.
     * @param filter  the search criteria.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @param request the requested page.
     * @return a page of the matching debriefs, the newest first, then by id.
     */
    Page<Debrief> search(String faction, DebriefFilter filter, UUID viewer, PageRequest request);

    /**
     * Stores the debrief with its team and its history entry in one transaction: both are stored, or neither
     * (ADR-053).
     *
     * @param debrief the debrief to create or update.
     * @param entry   the history entry of the change.
     * @return the persisted debrief.
     */
    Debrief save(Debrief debrief, HistoryEntry entry);
}
