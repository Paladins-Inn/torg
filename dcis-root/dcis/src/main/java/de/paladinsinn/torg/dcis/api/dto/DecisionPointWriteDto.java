/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * The fields of a new or changed decision point (ADR-006, ADR-062).
 *
 * @param version          the version the caller read; {@code null} skips the check; ignored at creation.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param longText         the world history as Markdown.
 * @param image            the id of an image of the shared image function; {@code null} for none.
 * @param earliestStart    the start of the time window, with an offset; stored in UTC.
 * @param target           the target time, with an offset; stored in UTC.
 * @param factions         the slugs of the factions.
 * @param historyEntry     the text of the history entry; {@code null} or blank for the default text.
 * @param ced              the Core Earth Date (CED), a day without a time zone, or {@code null}.
 */
public record DecisionPointWriteDto(
        Integer version,
        String name,
        String shortDescription,
        String longText,
        String image,
        OffsetDateTime earliestStart,
        OffsetDateTime target,
        List<String> factions,
        String historyEntry,
        LocalDate ced
) {
}
