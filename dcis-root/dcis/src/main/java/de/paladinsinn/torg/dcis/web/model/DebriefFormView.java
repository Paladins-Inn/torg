/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The form to create or edit a debrief.
 *
 * @param frame        the layout data.
 * @param create       whether a debrief is created.
 * @param action       the target of the form.
 * @param cancelUrl    where cancel leads to.
 * @param version      the version the form was opened with; {@code null} when creating.
 * @param briefing     the name of the mission and the date of the briefing.
 * @param success      the chosen success.
 * @param successes    the successes to choose from.
 * @param description  the description.
 * @param members      the debriefs of the operatives.
 * @param historyEntry the text of the history entry.
 * @param historyUrl   the history fragment; {@code null} when creating.
 * @param errors       the localised errors.
 * @param ced          the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record DebriefFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        Integer version,
        String briefing,
        String success,
        List<Option> successes,
        String description,
        List<Member> members,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        String ced
) {
    /**
     * @param operativeId the id of the operative; part of the names of the fields.
     * @param name        the name of the operative.
     * @param successes   the successes to choose from.
     * @param description the description.
     */
    public record Member(String operativeId, String name, List<Option> successes, String description) {
    }
}
