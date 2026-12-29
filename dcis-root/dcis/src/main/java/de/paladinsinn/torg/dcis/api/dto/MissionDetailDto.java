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
 * A single mission (ADR-006). All timestamps are UTC.
 *
 * @param id                         the id.
 * @param version                    the stored version; a change sends it back for optimistic locking.
 * @param name                       the name.
 * @param description                the description.
 * @param factions                   the slugs of the factions (tenants) the mission is assigned to, sorted.
 * @param start                      the first date the mission is available for play.
 * @param end                        the end of the period (exclusive): start plus period.
 * @param period                     the period as ISO 8601 text, for example {@code P3M}.
 * @param published                  whether the mission is published.
 * @param driveThruUrl               the URL of the publication on DriveThruRPG, if set.
 * @param successCriteria            the criteria of a success.
 * @param goodSuccessCriteria        the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param imageUrl                   the title image as the browser loads it, if there is one.
 * @param created                    when the mission was created.
 * @param modified                   when the mission was changed last.
 * @param deleted                    whether the mission is deleted.
 * @param deletedAt                  when the mission was deleted; only for deleted missions.
 * @param ced                        the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MissionDetailDto(
        UUID id,
        Integer version,
        String name,
        String description,
        List<String> factions,
        Instant start,
        Instant end,
        String period,
        boolean published,
        String driveThruUrl,
        String successCriteria,
        String goodSuccessCriteria,
        String outstandingSuccessCriteria,
        String imageUrl,
        Instant created,
        Instant modified,
        boolean deleted,
        Instant deletedAt,
        LocalDate ced
) {
}
