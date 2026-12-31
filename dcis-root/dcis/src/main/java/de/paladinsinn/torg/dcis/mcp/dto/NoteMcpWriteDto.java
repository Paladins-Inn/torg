/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * The fields of a note to operatives that a manager writes.
 *
 * @param name         the name.
 * @param factions     the slugs of the factions.
 * @param description  the description.
 * @param internalNote the internal note.
 * @param ced          the Core Earth Date.
 * @param publishDate  the publication time.
 * @param start        the start.
 * @param period       the period (ISO 8601), for example {@code P1M}.
 * @param imageUrl     the URL of an uploaded image.
 * @param historyEntry the text of the history entry.
 */
public record NoteMcpWriteDto(
        @Nullable String name,
        @Nullable List<String> factions,
        @Nullable String description,
        @Nullable String internalNote,
        @Nullable LocalDate ced,
        @Nullable OffsetDateTime publishDate,
        @Nullable OffsetDateTime start,
        @Nullable String period,
        @Nullable String imageUrl,
        @Nullable String historyEntry
) {
}
