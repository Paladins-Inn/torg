/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A row of the tab of the debriefs and reports of a decision point (ADR-062).
 *
 * @param source  the localised source: mission or report.
 * @param name    the name of the mission or report.
 * @param url     the detail page of the debrief or of the report.
 * @param faction the localised name of the faction.
 * @param date    the localised date.
 * @param outcome the localised result.
 * @param key     the slug of the result, for example {@code good}.
 * @param ced     the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record OutcomeRowView(String source, String name, String url, String faction, String date, String outcome,
                             String key, String ced) {
}
