/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * The writable fields of a mission. Name, description, DriveThruRPG URL, the three success criteria, and the title
 * image are replaced; factions, start, period, and publication keep their value when absent. At creation, absent
 * factions assign the mission to the faction of the request, an absent start is now, an absent period is three months,
 * and an absent publication is unpublished.
 *
 * @param version                    the version that the caller read; {@code null} skips the check of concurrent
 *                                   changes.
 * @param name                       the name.
 * @param description                the description.
 * @param factions                   the slugs of the factions (tenants); they replace the stored factions.
 * @param start                      the first date the mission is available for play; stored in UTC.
 * @param period                     the period as ISO 8601 text, for example {@code P3M}.
 * @param published                  whether the mission is published.
 * @param driveThruUrl               the URL of the publication on DriveThruRPG.
 * @param successCriteria            the criteria of a success.
 * @param goodSuccessCriteria        the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param imageUrl                   the title image: an uploaded image ({@code /images/{uuid}}) or an {@code https://}
 *                                   URL.
 * @param historyEntry               the text of the history entry of the change; absent or blank for the default text
 *                                   (ADR-053).
 * @param ced                        the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
public record MissionWriteDto(
        Integer version,
        String name,
        String description,
        List<String> factions,
        OffsetDateTime start,
        String period,
        Boolean published,
        String driveThruUrl,
        String successCriteria,
        String goodSuccessCriteria,
        String outstandingSuccessCriteria,
        String imageUrl,
        String historyEntry,
        LocalDate ced
) {
}
