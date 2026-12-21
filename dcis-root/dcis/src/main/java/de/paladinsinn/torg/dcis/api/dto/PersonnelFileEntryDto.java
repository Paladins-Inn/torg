/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One entry of the personnel file of an operative, the shared schema {@code PersonnelFileEntry} of the contract: a
 * mission or a report. The personnel file names no user; money and payment are never part of the API.
 *
 * @param kind     {@code mission} or {@code report}.
 * @param uid      the mission or report uid.
 * @param name     the name of the mission or report.
 * @param date     the date of the mission or report.
 * @param xp       the XP awarded.
 * @param success  the success rating: {@code none}, {@code failed}, {@code success}, {@code good}, or
 *                 {@code outstanding}.
 * @param report   the text of the handler, if any.
 * @param created  when the entry was created.
 * @param modified when the entry was last changed.
 * @param deleted  when the entry was deleted; only present for deleted entries.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PersonnelFileEntryDto(
        String kind,
        UUID uid,
        String name,
        OffsetDateTime date,
        long xp,
        String success,
        String report,
        OffsetDateTime created,
        OffsetDateTime modified,
        OffsetDateTime deleted
) {
}
