/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * A handler to block from a briefing (ADR-056).
 *
 * @param handler the id of the user profile of the handler.
 */
public record BlockedHandlerWriteDto(UUID handler) {
}
