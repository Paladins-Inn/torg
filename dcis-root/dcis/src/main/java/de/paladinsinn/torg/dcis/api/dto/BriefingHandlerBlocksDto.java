/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The handlers blocked from a briefing and the handlers of its registered operatives whom the caller may block
 * (ADR-056).
 *
 * @param blocked   the blocked handlers, ordered by their names; hidden profiles last.
 * @param blockable the handlers of the registered operatives that are neither blocked nor the commander.
 */
public record BriefingHandlerBlocksDto(List<BlockedHandlerDto> blocked, List<BlockedHandlerDto> blockable) {
}
