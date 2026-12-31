/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The page of the handlers blocked from a briefing (ADR-056): the commander, a judge, or an admin blocks the handlers
 * of the registered operatives and lifts the blocks.
 *
 * @param frame       the layout data.
 * @param briefingUrl the page of the briefing; the actions are below it.
 * @param blocked     the blocked handlers.
 * @param blockable   the handlers of the registered operatives that the reader may block.
 * @param errors      the localised errors of the last action.
 */
public record BriefingHandlerBlocksView(
        Frame frame,
        String briefingUrl,
        List<HandlerRow> blocked,
        List<HandlerRow> blockable,
        List<String> errors
) {
    /**
     * @return the URL of the page and the base of its actions.
     */
    public String url() {
        return briefingUrl + "/blocked-handlers";
    }

    /**
     * One handler.
     *
     * @param id         the id of the user profile, the parameter of the actions.
     * @param name       the name of the profile, or a text with its id if the reader may not see it.
     * @param operatives the names of the operatives of the handler with a registration for the briefing; empty for
     *                   none.
     */
    public record HandlerRow(String id, String name, String operatives) {
    }
}
