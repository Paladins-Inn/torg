/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: blocking handlers from a briefing and lifting the blocks (ADR-056). Only the commander of the briefing,
 * {@code JUDGE}, and {@code ADMIN} change them ({@link BriefingVisibility#canBlockHandlers}). A blocked handler
 * registers no operative for the briefing, and nobody registers, adds, or confirms an operative of the handler. A block
 * changes neither the blacklists of the user profiles nor the arbitration-blocklist. Each change writes a
 * {@code private} history entry of the briefing (ADR-053).
 *
 * @author klenkes74
 * @since 5.0.1
 */
public interface BriefingHandlerBlockCommand {
    /**
     * Blocks a handler from the briefing and removes the registrations of the operatives of the handler for it; a
     * declined registration stays, so the decline of the commander stays as well. A handler who is blocked already
     * stays blocked, and nothing changes.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the active briefing.
     * @param handler          the id of the user profile of the handler: a profile that the caller may see, the owner
     *                         of an operative with a registration for the briefing, or a blocked handler.
     * @param caller           the caller.
     * @return the blocked handlers after the change, as {@link BriefingHandlerBlockQuery#blockedHandlers} lists them.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, belongs to another faction, or
     *                                        the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees the briefing but may not manage its handler blocks.
     * @throws InvalidBriefingException       if the handler is unknown to the caller or commands the briefing.
     */
    List<HandlerEntry> block(String requestedFaction, UUID briefing, UUID handler, OperativeCaller caller);

    /**
     * Lifts the block of a handler; a handler who is not blocked changes nothing. The handler may register operatives
     * again, as far as the other participation restrictions allow it.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the active briefing.
     * @param handler          the id of the user profile of the handler.
     * @param caller           the caller.
     * @return the blocked handlers after the change.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, belongs to another faction, or
     *                                        the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees the briefing but may not manage its handler blocks.
     */
    List<HandlerEntry> unblock(String requestedFaction, UUID briefing, UUID handler, OperativeCaller caller);
}
