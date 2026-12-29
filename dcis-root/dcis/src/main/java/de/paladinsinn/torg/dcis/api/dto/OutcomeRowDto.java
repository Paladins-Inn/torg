/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One row of the evaluation of a decision point: a debrief of a mission or a report (ADR-062).
 *
 * @param source   {@code mission} or {@code report}.
 * @param id       the id of the debrief or of the report.
 * @param target   the id of the mission of the debrief, or of the report.
 * @param briefing the id of the briefing of a debrief; {@code null} for a report.
 * @param name     the name of the mission or of the report.
 * @param faction  the slug of the faction of the briefing or of the report.
 * @param date     the date of the briefing or of the report (UTC).
 * @param outcome  the slug of the result.
 * @param ced      the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OutcomeRowDto(String source, UUID id, UUID target, UUID briefing, String name, String faction,
                            Instant date, String outcome, LocalDate ced) {
}
