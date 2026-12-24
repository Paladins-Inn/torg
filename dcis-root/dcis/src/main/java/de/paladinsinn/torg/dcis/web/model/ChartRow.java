/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One row of the table next to a pie chart of the evaluation of a decision point (ADR-062, to-do 53 D8).
 *
 * @param key     the language neutral key of the row, for example {@code good} or {@code without-result}.
 * @param label   the localised label.
 * @param count   the localised count.
 * @param percent the localised percentage of the total; {@code null} for the row "without result", which is no slice.
 */
public record ChartRow(String key, String label, String count, String percent) {
}
