/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The XP of a rating of a decision point for one faction (ADR-062).
 *
 * @param faction      the slug of the faction.
 * @param xp           the XP of the latest rating.
 * @param balanceAfter the XP balance of the faction after the booking of the rating.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AwardDto(String faction, int xp, int balanceAfter) {
}
