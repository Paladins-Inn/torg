/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The evaluation of a decision point: two pie charts as server-generated SVG, each with a table of its values and its
 * total (ADR-062, to-do 53 D8 and D9).
 *
 * @param debriefChart the SVG of the chart of the debriefs; safe to embed unescaped.
 * @param debriefRows  the rows of the table of the missions, the row "without result" last.
 * @param missionTotal the localised total of the table of the missions: the debriefs plus the missions without result.
 * @param reportChart  the SVG of the chart of the reports; safe to embed unescaped.
 * @param reportRows   the rows of the table of the reports.
 * @param reportTotal  the localised total of the reports.
 */
public record EvaluationView(String debriefChart, List<ChartRow> debriefRows, String missionTotal, String reportChart,
                             List<ChartRow> reportRows, String reportTotal) {
}
