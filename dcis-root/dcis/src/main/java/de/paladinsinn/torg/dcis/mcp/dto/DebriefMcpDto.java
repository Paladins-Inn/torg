/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A debrief with the personal ratings that the caller may read.
 *
 * @param id          the id.
 * @param briefing    the id of the briefing.
 * @param ced         the Core Earth Date.
 * @param success     the success level slug of the team.
 * @param description the description of the mission.
 * @param created     the creation time.
 * @param modified    the time of the last change.
 * @param deleted     the deletion time; {@code null} if not deleted.
 * @param team        the personal ratings the caller may read.
 */
public record DebriefMcpDto(UUID id, UUID briefing, LocalDate ced, String success, String description,
                            OffsetDateTime created, OffsetDateTime modified, OffsetDateTime deleted,
                            List<OperativeDebriefMcpDto> team) {
}
