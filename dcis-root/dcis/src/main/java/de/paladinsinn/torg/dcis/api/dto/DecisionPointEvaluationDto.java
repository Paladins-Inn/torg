/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The evaluation numbers of a decision point (ADR-062).
 *
 * @param debriefs              the debriefs of the missions per success level.
 * @param debriefTotal          the number of the debriefs.
 * @param missionsWithoutResult the number of the missions without a debrief.
 * @param missionTotal          the debriefs plus the missions without result.
 * @param reports               the reports per success level.
 * @param reportTotal           the number of the reports.
 */
public record DecisionPointEvaluationDto(List<LevelCountDto> debriefs, long debriefTotal, long missionsWithoutResult,
                                         long missionTotal, List<LevelCountDto> reports, long reportTotal) {
}
