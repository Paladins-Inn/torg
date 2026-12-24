/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * The evaluation numbers of a decision point (ADR-062): the debriefs of the assigned missions per success level, the
 * assigned missions without a debrief ("without result", D8: a row of the table, no slice of the chart), and the
 * assigned reports per success level.
 *
 * @param debriefs              the number of debriefs per success level; missing levels count {@code 0}.
 * @param missionsWithoutResult the number of assigned missions without a debrief of the decision point.
 * @param reports               the number of assigned reports per success level; missing levels count {@code 0}.
 * @author klenkes74
 * @since 2.1.1
 */
public record DecisionPointEvaluation(Map<DebriefSuccess, Long> debriefs, long missionsWithoutResult,
                                      Map<ReportSuccess, Long> reports) {
    /**
     * Completes the maps with every level.
     *
     * @param debriefs              the number of debriefs per success level.
     * @param missionsWithoutResult the number of assigned missions without a debrief.
     * @param reports               the number of reports per success level.
     */
    public DecisionPointEvaluation {
        Map<DebriefSuccess, Long> completeDebriefs = new EnumMap<>(DebriefSuccess.class);
        for (DebriefSuccess level : DebriefSuccess.values()) {
            completeDebriefs.put(level, debriefs == null ? 0L : debriefs.getOrDefault(level, 0L));
        }
        Map<ReportSuccess, Long> completeReports = new EnumMap<>(ReportSuccess.class);
        for (ReportSuccess level : ReportSuccess.values()) {
            completeReports.put(level, reports == null ? 0L : reports.getOrDefault(level, 0L));
        }
        debriefs = Collections.unmodifiableMap(completeDebriefs);
        reports = Collections.unmodifiableMap(completeReports);
    }

    /** @return an evaluation without any debrief, mission, or report. */
    public static DecisionPointEvaluation empty() {
        return new DecisionPointEvaluation(Map.of(), 0, Map.of());
    }

    /** @return the number of debriefs: the total of the chart of the missions. */
    public long debriefTotal() {
        return debriefs.values().stream().mapToLong(Long::longValue).sum();
    }

    /** @return the number of debriefs plus the missions without result: the total of the table of the missions. */
    public long missionTotal() {
        return debriefTotal() + missionsWithoutResult;
    }

    /** @return the number of assigned reports: the total of the chart and the table of the reports. */
    public long reportTotal() {
        return reports.values().stream().mapToLong(Long::longValue).sum();
    }
}
