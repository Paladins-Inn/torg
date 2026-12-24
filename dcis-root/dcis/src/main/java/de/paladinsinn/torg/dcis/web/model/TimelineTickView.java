/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A tick of the axis of the timeline of the decision points (ADR-062); decorative, hidden from assistive technology.
 *
 * @param label    the localised label: a year, a month, or a day.
 * @param position the position on the axis as CSS percentage, for example {@code 12.500%}.
 */
public record TimelineTickView(String label, String position) {
}
