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
 * A decision point with all its data and its rating (ADR-006, ADR-062). All timestamps are UTC.
 *
 * @param id               the id.
 * @param version          the stored version for optimistic locking.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param longText         the world history as Markdown.
 * @param image            the id of the image of the shared image function, if there is one.
 * @param imageUrl         the image as the browser loads it, if there is one.
 * @param earliestStart    the start of the time window, included.
 * @param target           the target time, the end of the time window, included.
 * @param factions         the slugs of the factions, sorted.
 * @param state            the state: {@code open}, {@code due}, or {@code rated}.
 * @param rated            the time of the latest rating; {@code null} while unrated.
 * @param awards           the XP of the latest rating per faction, sorted by faction; empty while unrated.
 * @param created          when the decision point was created.
 * @param modified         when the decision point was changed last.
 * @param deleted          whether the decision point is deleted.
 * @param deletedAt        when the decision point was deleted; only for deleted ones.
 * @param ced              the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DecisionPointDetailDto(
        UUID id,
        Integer version,
        String name,
        String shortDescription,
        String longText,
        UUID image,
        String imageUrl,
        Instant earliestStart,
        Instant target,
        List<String> factions,
        String state,
        Instant rated,
        List<AwardDto> awards,
        Instant created,
        Instant modified,
        boolean deleted,
        Instant deletedAt,
        LocalDate ced
) {
}
