/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The submitted fields of the form of a report.
 *
 * @param name         the name.
 * @param factionSlug  the slug of the faction; not named {@code faction}, which names the faction of a request.
 * @param note         the id of the note to operatives; blank for none.
 * @param date         the date as the input shows it.
 * @param success      the success state.
 * @param historyEntry the text of the history entry.
 * @param version      the version the user opened; {@code null} or blank for a new report.
 */
public record ReportFormInput(
        String name,
        String factionSlug,
        String note,
        String date,
        String success,
        String historyEntry,
        String version
) {
}
