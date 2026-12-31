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
 * The fields of a briefing that a commander writes.
 *
 * @param faction        the faction slug; a new briefing without it belongs to the default faction.
 * @param mission        the id of the mission; only for a new briefing.
 * @param ced            the Core Earth Date.
 * @param date           the start, on a 5-minute raster.
 * @param timeZone       the IANA time zone of the briefing, for example {@code Europe/Berlin}.
 * @param location       the location.
 * @param maxOperatives  the number of places.
 * @param reservedPlaces the number of reserved places.
 * @param historyEntry   the text of the history entry.
 */
public record BriefingMcpWriteDto(
        @Nullable String faction,
        @Nullable UUID mission,
        @Nullable LocalDate ced,
        @Nullable OffsetDateTime date,
        @Nullable String timeZone,
        @Nullable String location,
        @Nullable Integer maxOperatives,
        @Nullable Integer reservedPlaces,
        @Nullable String historyEntry
) {
}
