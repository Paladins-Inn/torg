/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;

import java.util.UUID;

/**
 * An operative of a row of the evaluation of a decision point: an operative with a debrief of its own in the debrief,
 * or with a confirmed registration for the report (ADR-062). One entry per operative and row.
 *
 * @param operative the id of the operative.
 * @param name      the name of the operative.
 * @param faction   the slug of the faction of the operative.
 * @param success   the success level of the operative itself: its debrief in the debrief, or its debrief in the report;
 *                  {@code null} while the commander of the report has not written it. The outcome filter of the
 *                  operatives applies this level, not the result of the row (decision F28).
 * @param row       the row of the debrief or report.
 * @author klenkes74
 * @since 2.1.1
 */
public record OutcomeOperative(UUID operative, String name, String faction, CampaignOutcome success,
                               OutcomeRow row) {
}
