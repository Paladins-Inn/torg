/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One entry of a list of a tab of a decision point: a mission, a report, or a note to operatives (ADR-062).
 *
 * @param url   the detail page.
 * @param name  the name.
 * @param date  the localised date.
 * @param badge the localised badge, for example the success of a report; {@code null} for none.
 * @param ced   the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record LinkRow(String url, String name, String date, String badge, String ced) {
}
