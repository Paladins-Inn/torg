/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

/**
 * A handler blocked from a briefing, or a handler whom the caller may block (ADR-056).
 *
 * @param id         the id of the user profile of the handler.
 * @param name       the name of the profile; absent if the caller may not see it.
 * @param operatives the names of the operatives of the handler with a registration for the briefing, sorted.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BlockedHandlerDto(UUID id, String name, List<String> operatives) {
}
