/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Debrief;

import java.util.UUID;

/**
 * Driving port: changing debriefs. The commander of the briefing and the managers change the debrief
 * ({@link BriefingVisibility#canEdit}). The debrief inherits the faction of its briefing; it has no faction of its
 * own. Every change writes its history entry in the transaction of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface DebriefCommand {
    /**
     * Creates the debrief of a briefing from a draft: success, description, and the debriefs of the operatives. Only
     * operatives with a confirmed registration for the briefing get a debrief.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     *                         A faction other than the faction of the briefing answers like a missing briefing.
     * @param briefing         the id of the briefing.
     * @param debrief          the draft of the debrief.
     * @param historyEntry     the text of the history entry; {@code null} or blank for {@code Created debrief}.
     * @param caller           the caller; the commander or a manager.
     * @return the created debrief.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the briefing.
     * @throws DebriefExistsException         if the briefing has a debrief already, deleted ones included.
     * @throws InvalidDebriefException        if the debrief violates the rules or names an operative that did not
     *                                        take part.
     */
    Debrief create(String requestedFaction, UUID briefing, Debrief debrief, String historyEntry,
                   OperativeCaller caller);

    /**
     * Changes success, description, and the debriefs of the operatives; the briefing stays.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the debrief.
     * @param changes          the changed debrief; its version is the version the user opened ({@code null} skips
     *                         the check).
     * @param historyEntry     the text of the history entry; {@code null} or blank for {@code Modified debrief}.
     * @param caller           the caller; the commander or a manager.
     * @return the changed debrief.
     * @throws DebriefNotFoundException       if the debrief does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the debrief.
     * @throws ConcurrentChangeException      if the debrief has changed since the user opened it.
     * @throws InvalidDebriefException        if the debrief violates the rules or names an operative that did not
     *                                        take part.
     */
    Debrief update(String requestedFaction, UUID id, Debrief changes, String historyEntry, OperativeCaller caller);

    /**
     * Deletes a debrief (soft delete); its briefing and mission stay unchanged. Does nothing if the debrief does not
     * exist or is deleted already.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the debrief.
     * @param caller           the caller; the commander or a manager.
     * @throws OperativeAccessDeniedException if the caller may not change the debrief.
     */
    void delete(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Restores a deleted debrief; an active debrief stays unchanged.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the debrief.
     * @param caller           the caller; the commander or a manager.
     * @return the restored debrief.
     * @throws DebriefNotFoundException       if the debrief does not exist or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the debrief.
     */
    Debrief restore(String requestedFaction, UUID id, OperativeCaller caller);
}
