/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * The copy of the DCIS object of a news article, as the editing page shows it (ADR-065). An operative without a consent
 * to the naming has no publishable data.
 *
 * @param kind     the kind of the DCIS object.
 * @param id       the id of the DCIS object.
 * @param name     the name.
 * @param summary  the short description.
 * @param longText the long text.
 * @param factions the factions of the object.
 * @param ced      the Core Earth Date; {@code null} if not known.
 * @param happened the time of the game; {@code null} if not known.
 * @param outcome  the outcome; {@code null} if none.
 * @param xp       the experience points; {@code null} if none.
 * @param deleted  the time the DCIS deleted the object; {@code null} if it exists.
 */
public record EditorSourceMcpDto(SourceKind kind, UUID id, String name, String summary, String longText,
                                 Set<String> factions, LocalDate ced, Instant happened, String outcome, Integer xp,
                                 Instant deleted) {
}
