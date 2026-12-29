/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One row of the evaluation of a decision point: a debrief of an assigned mission or an assigned report (ADR-062).
 *
 * @param source   the source of the row.
 * @param id       the id of the debrief or of the report.
 * @param target   the id of the mission of the debrief, or of the report.
 * @param briefing the id of the briefing of the debrief; {@code null} for a report.
 * @param name     the name of the mission or of the report.
 * @param faction  the slug of the faction of the briefing or of the report.
 * @param date     the date of the briefing or of the report.
 * @param outcome  the result of the debrief or of the report.
 * @param ced      the Core Earth Date (CED), or {@code null} (ADR-062).
 * @author klenkes74
 * @since 2.1.1
 */
public record OutcomeRow(OutcomeSource source, UUID id, UUID target, UUID briefing, String name, String faction,
                         OffsetDateTime date, OutcomeLevel outcome, LocalDate ced) {
}
