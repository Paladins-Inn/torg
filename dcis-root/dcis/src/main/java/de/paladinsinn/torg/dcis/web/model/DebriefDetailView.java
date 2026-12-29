/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The detail page of a debrief.
 *
 * @param frame       the layout data.
 * @param id          the id of the debrief.
 * @param briefingUrl the page of the briefing.
 * @param briefing    the name of the mission and the date of the briefing.
 * @param success     the localised success.
 * @param description the description.
 * @param deleted     whether the debrief is deleted.
 * @param entries     the debriefs of the operatives.
 * @param canEdit     whether the reader may change the debrief.
 * @param errors      the localised errors of the last action.
 * @param ced         the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record DebriefDetailView(
        Frame frame,
        String id,
        String briefingUrl,
        String briefing,
        String success,
        String description,
        boolean deleted,
        List<Entry> entries,
        boolean canEdit,
        List<String> errors,
        String ced
) {
    /**
     * @return the base URL of the debrief, the target of its actions.
     */
    public String url() {
        return frame.debriefUrl(id);
    }

    /**
     * @param operative    the name of the operative.
     * @param operativeUrl the page of the operative.
     * @param success      the localised success.
     * @param description  the description.
     */
    public record Entry(String operative, String operativeUrl, String success, String description) {
    }
}
