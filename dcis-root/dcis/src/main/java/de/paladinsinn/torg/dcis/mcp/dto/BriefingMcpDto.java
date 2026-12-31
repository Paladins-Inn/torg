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
 * A briefing as the caller may see it; the use case removes the commander for a caller who may not see it.
 *
 * @param id             the id.
 * @param mission        the id of the mission.
 * @param faction        the faction slug.
 * @param commander      the id of the user profile of the commander; {@code null} if hidden.
 * @param commanderName  the name of the commander; {@code null} if hidden.
 * @param ced            the Core Earth Date.
 * @param date           the start (UTC).
 * @param timeZone       the time zone of the briefing.
 * @param location       the location.
 * @param maxOperatives  the number of places.
 * @param reservedPlaces the number of reserved places.
 * @param created        the creation time.
 * @param modified       the time of the last change.
 * @param deleted        the deletion time; {@code null} if not deleted.
 * @param participants   the registered operatives; empty in lists.
 */
public record BriefingMcpDto(UUID id, UUID mission, String faction, UUID commander, String commanderName,
                             LocalDate ced, OffsetDateTime date, String timeZone, String location,
                             int maxOperatives, int reservedPlaces, OffsetDateTime created, OffsetDateTime modified,
                             OffsetDateTime deleted, List<ParticipantTile> participants) {
}
