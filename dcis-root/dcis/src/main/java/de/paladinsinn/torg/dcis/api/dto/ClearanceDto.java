/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The security clearance of an operative, derived from its XP.
 *
 * @param level  the level: alpha, beta, gamma, delta or omega.
 * @param symbol the Greek symbol of the level.
 */
public record ClearanceDto(String level, String symbol) {
}
