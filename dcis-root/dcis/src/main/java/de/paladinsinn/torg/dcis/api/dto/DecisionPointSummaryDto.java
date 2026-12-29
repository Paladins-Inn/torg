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
 * A decision point in a list (ADR-006, ADR-062). All timestamps are UTC.
 *
 * @param id               the id.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param imageUrl         the image as the browser loads it, if there is one.
 * @param earliestStart    the start of the time window, included.
 * @param target           the target time, the end of the time window, included.
 * @param factions         the slugs of the factions, sorted.
 * @param state            the state: {@code open}, {@code due}, or {@code rated}.
 * @param rated            the time of the latest rating; {@code null} while unrated.
 * @param deleted          whether the decision point is deleted.
 * @param ced              the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DecisionPointSummaryDto(
        UUID id,
        String name,
        String shortDescription,
        String imageUrl,
        Instant earliestStart,
        Instant target,
        List<String> factions,
        String state,
        Instant rated,
        boolean deleted,
        LocalDate ced
) {
}
