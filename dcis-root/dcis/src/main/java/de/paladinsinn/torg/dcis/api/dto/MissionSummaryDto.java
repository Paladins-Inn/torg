/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A mission in a list (ADR-006). All timestamps are UTC.
 *
 * @param id        the id.
 * @param name      the name.
 * @param factions  the slugs of the factions (tenants) the mission is assigned to, sorted.
 * @param start     the first date the mission is available for play.
 * @param end       the end of the period (exclusive): start plus period.
 * @param period    the period as ISO 8601 text, for example {@code P3M}.
 * @param published whether the mission is published.
 * @param imageUrl  the title image as the browser loads it, if there is one.
 * @param deleted   whether the mission is deleted.
 * @param deletedAt when the mission was deleted; only for deleted missions.
 * @param ced       the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MissionSummaryDto(
        UUID id,
        String name,
        List<String> factions,
        Instant start,
        Instant end,
        String period,
        boolean published,
        String imageUrl,
        boolean deleted,
        Instant deletedAt,
        LocalDate ced
) {
}
