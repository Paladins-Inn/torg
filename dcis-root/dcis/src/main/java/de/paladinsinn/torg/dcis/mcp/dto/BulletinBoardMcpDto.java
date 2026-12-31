/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;

import java.util.List;

/**
 * The bulletin board of a faction: the active notes to operatives and the open briefings.
 *
 * @param notes     the active notes.
 * @param briefings the open briefings.
 */
public record BulletinBoardMcpDto(List<NoteTeaser> notes, McpPage<BriefingTeaser> briefings) {
}
