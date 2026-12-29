/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * An operative of the tab of the operatives of a decision point (ADR-062).
 *
 * @param name    the name of the operative.
 * @param url     the detail page of the operative.
 * @param faction the localised name of the faction of the operative.
 * @param success the localised success level of the operative itself; the text of a missing level if not written.
 * @param row     the name of the mission or report of the row.
 * @param rowUrl  the detail page of the debrief or report of the row.
 * @param date    the localised date of the row.
 * @param ced     the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record OutcomeOperativeView(String name, String url, String faction, String success, String row, String rowUrl,
                                   String date, String ced) {
}
