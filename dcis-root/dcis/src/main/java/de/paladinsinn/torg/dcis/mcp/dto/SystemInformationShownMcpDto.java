/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import java.util.Map;

/**
 * The system information that the bar above the content shows to every visitor (ADR-059).
 *
 * @param texts the texts by language tag.
 * @param start the start of the display (UTC).
 * @param end   the end of the display (UTC); {@code null} for none.
 */
public record SystemInformationShownMcpDto(Map<String, String> texts, String start, String end) {
}
