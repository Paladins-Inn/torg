/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The create and edit form of a report.
 *
 * @param frame        the layout data.
 * @param create       whether a report is handed in.
 * @param action       the target of the form.
 * @param cancelUrl    where Cancel leads.
 * @param id           the id of the report; {@code null} when creating.
 * @param version      the version the user opened; {@code null} when creating.
 * @param commander    the commander; the signed in user when creating.
 * @param commanderUrl the page of the commander.
 * @param name         the name.
 * @param faction      the localised faction of the report: the selected one when creating; it never changes.
 * @param notes        the notes to select, with the first option for none.
 * @param date         the date for the input.
 * @param successes    the success states to select.
 * @param historyEntry the text of the history entry.
 * @param historyUrl   the history fragment; {@code null} when creating.
 * @param errors       the translated errors.
 * @param imageUrl     the URL of the title image for the URL input; {@code null} for none.
 * @param imageSrc     the preview of the title image as the browser loads it; {@code null} for none.
 * @param ced          the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record ReportFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        String version,
        String commander,
        String commanderUrl,
        String name,
        String faction,
        List<Option> notes,
        String date,
        List<Option> successes,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        String imageUrl,
        String imageSrc,
        String ced
) {
}
