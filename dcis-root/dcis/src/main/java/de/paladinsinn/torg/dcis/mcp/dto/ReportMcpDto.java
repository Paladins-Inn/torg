/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A report as the caller may see it, without the personal ratings of the operatives (they are shown by
 * {@code operative_reports} to those who may read them).
 *
 * @param id            the id.
 * @param name          the name.
 * @param faction       the faction slug.
 * @param commander     the id of the user profile of the commander.
 * @param commanderName the name of the commander.
 * @param note          the id of the note to operatives the report answers; {@code null} for none.
 * @param ced           the Core Earth Date.
 * @param date          the date (UTC).
 * @param success       the success level slug.
 * @param imageUrl      the image.
 * @param created       the creation time.
 * @param modified      the time of the last change.
 * @param deleted       the deletion time; {@code null} if not deleted.
 * @param participants  the registered operatives; empty in lists.
 */
public record ReportMcpDto(UUID id, String name, String faction, UUID commander, String commanderName, UUID note,
                           LocalDate ced, OffsetDateTime date, String success, String imageUrl,
                           OffsetDateTime created, OffsetDateTime modified, OffsetDateTime deleted,
                           List<ParticipantTile> participants) {
}
