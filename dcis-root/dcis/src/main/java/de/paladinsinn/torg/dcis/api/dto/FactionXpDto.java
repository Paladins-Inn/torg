/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * The XP account of a faction (ADR-062).
 *
 * @param faction  the slug of the faction.
 * @param balance  the XP balance.
 * @param version  the version of the account for optimistic locking; {@code null} while nothing was booked.
 * @param modified the time of the last change (UTC); {@code null} while nothing was booked.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactionXpDto(String faction, int balance, Integer version, Instant modified) {
}
