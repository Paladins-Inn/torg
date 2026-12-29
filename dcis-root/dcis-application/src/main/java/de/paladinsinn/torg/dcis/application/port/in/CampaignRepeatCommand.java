/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * Sends the present state of the campaign and of all data objects with a Core Earth Date again (ADR-003, ADR-062), for a
 * receiver that missed events or starts new.
 *
 * @author klenkes74
 * @since 4.4.0
 */
public interface CampaignRepeatCommand {
    /**
     * Publishes the event {@code updated} for the campaign and for every active mission, briefing, debrief, note to
     * operatives, report, and decision point. Nothing changes, and no history entry is written.
     *
     * @param caller the caller; only {@code ADMIN}.
     * @return the number of the sent objects.
     * @throws OperativeAccessDeniedException if the caller is no admin.
     */
    int repeatAll(OperativeCaller caller);
}
