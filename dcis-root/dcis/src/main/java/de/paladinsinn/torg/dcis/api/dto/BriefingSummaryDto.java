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
 * A briefing in the list of a user profile (ADR-056).
 *
 * @param id          the id of the briefing.
 * @param missionName the name of the mission of the briefing.
 * @param faction     the faction (tenant) slug.
 * @param date        the date and time of the briefing.
 * @param location    the location of the gaming table.
 * @param deletedAt   when the briefing was deleted; {@code null} for an active one.
 * @param ced         the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BriefingSummaryDto(UUID id, String missionName, String faction, OffsetDateTime date, String location,
                                 OffsetDateTime deletedAt, LocalDate ced) {
}
