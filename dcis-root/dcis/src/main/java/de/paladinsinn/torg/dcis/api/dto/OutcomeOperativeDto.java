/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * An operative of a row of the evaluation of a decision point (ADR-062).
 *
 * @param operative the id of the operative.
 * @param name      the name of the operative.
 * @param faction   the slug of the faction of the operative.
 * @param success   the slug of the success level of the operative itself; {@code null} while not written.
 * @param row       the row of the debrief or report.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OutcomeOperativeDto(UUID operative, String name, String faction, String success, OutcomeRowDto row) {
}
