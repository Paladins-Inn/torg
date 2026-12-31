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
 * A note to operatives; the internal note only for the managers.
 *
 * @param id           the id.
 * @param name         the name.
 * @param factions     the slugs of the factions.
 * @param description  the description.
 * @param internalNote the internal note; {@code null} for a caller who is no manager.
 * @param ced          the Core Earth Date.
 * @param publishDate  the publication time.
 * @param start        the start.
 * @param period       the period (ISO 8601).
 * @param imageUrl     the image.
 * @param created      the creation time.
 * @param modified     the time of the last change.
 * @param deleted      the deletion time; {@code null} if not deleted.
 */
public record NoteMcpDto(UUID id, String name, List<String> factions, String description, String internalNote,
                         LocalDate ced, OffsetDateTime publishDate, OffsetDateTime start, String period,
                         String imageUrl, OffsetDateTime created, OffsetDateTime modified, OffsetDateTime deleted) {
}
