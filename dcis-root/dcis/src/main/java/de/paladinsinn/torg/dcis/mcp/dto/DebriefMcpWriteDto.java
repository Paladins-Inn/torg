/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * The fields of a debrief that the commander writes.
 *
 * @param ced          the Core Earth Date.
 * @param success      the success level slug of the team.
 * @param description  the description of the mission.
 * @param team         the personal ratings of the confirmed operatives.
 * @param historyEntry the text of the history entry.
 */
public record DebriefMcpWriteDto(
        @Nullable LocalDate ced,
        @Nullable String success,
        @Nullable String description,
        @Nullable List<OperativeDebriefMcpDto> team,
        @Nullable String historyEntry
) {
}
