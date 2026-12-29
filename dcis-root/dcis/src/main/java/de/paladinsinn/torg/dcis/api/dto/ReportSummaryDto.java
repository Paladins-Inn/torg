/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A report in the list of a user profile (ADR-056).
 *
 * @param id        the id of the report.
 * @param name      the name of the report.
 * @param faction   the faction (tenant) slug.
 * @param date      the date and time of the report.
 * @param success   the name of the success level; {@code null} if there is none yet.
 * @param deletedAt when the report was deleted; {@code null} for an active one.
 * @param ced       the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReportSummaryDto(UUID id, String name, String faction, OffsetDateTime date, String success,
                               OffsetDateTime deletedAt, LocalDate ced) {
}
