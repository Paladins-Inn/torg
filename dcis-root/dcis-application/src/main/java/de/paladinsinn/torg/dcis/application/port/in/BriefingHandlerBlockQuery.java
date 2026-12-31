/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: reading the handlers blocked from a briefing (ADR-056). Only the commander of the briefing,
 * {@code JUDGE}, and {@code ADMIN} read them ({@link BriefingVisibility#canBlockHandlers}).
 *
 * @author klenkes74
 * @since 5.0.1
 */
public interface BriefingHandlerBlockQuery {
    /**
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the active briefing.
     * @param caller           the caller.
     * @return the blocked handlers, ordered by their names and then by their ids; hidden profiles last.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, belongs to another faction, or
     *                                        the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees the briefing but may not manage its handler blocks.
     */
    List<HandlerEntry> blockedHandlers(String requestedFaction, UUID briefing, OperativeCaller caller);

    /**
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the active briefing.
     * @param caller           the caller.
     * @return the handlers of the operatives with a registration for the briefing whom the caller may block: neither
     *         blocked already nor the commander; ordered like {@link #blockedHandlers}.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, belongs to another faction, or
     *                                        the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees the briefing but may not manage its handler blocks.
     */
    List<HandlerEntry> blockableHandlers(String requestedFaction, UUID briefing, OperativeCaller caller);
}
