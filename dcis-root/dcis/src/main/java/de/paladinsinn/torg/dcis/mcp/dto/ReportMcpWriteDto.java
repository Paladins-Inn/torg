/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The fields of a report that a commander writes.
 *
 * @param name         the name.
 * @param faction      the faction slug; only for a new report, the default faction if empty.
 * @param note         the id of the note to operatives the report answers.
 * @param ced          the Core Earth Date.
 * @param date         the date.
 * @param success      the success level slug.
 * @param imageUrl     the URL of an uploaded image.
 * @param historyEntry the text of the history entry.
 */
public record ReportMcpWriteDto(
        @Nullable String name,
        @Nullable String faction,
        @Nullable UUID note,
        @Nullable LocalDate ced,
        @Nullable OffsetDateTime date,
        @Nullable String success,
        @Nullable String imageUrl,
        @Nullable String historyEntry
) {
}
