/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;

import java.util.UUID;

/**
 * Filters of the rows and the operatives of the evaluation of a decision point (ADR-062). For the rows, the outcome is
 * the result of the debrief or the report. For the operatives, the outcome is the success level of the operative itself
 * (decision F28); source and target still select the rows of the operatives.
 *
 * @param outcome the outcome of the debrief or report, or the success level of the operative; {@code null} for any.
 * @param source  the source of the rows; {@code null} for debriefs and reports.
 * @param target  the id of one mission (its debriefs) or one report; {@code null} for all.
 * @author klenkes74
 * @since 2.1.1
 */
public record OutcomeFilter(CampaignOutcome outcome, OutcomeSource source, UUID target) {
    /** @return a filter matching every row. */
    public static OutcomeFilter all() {
        return new OutcomeFilter(null, null, null);
    }
}
