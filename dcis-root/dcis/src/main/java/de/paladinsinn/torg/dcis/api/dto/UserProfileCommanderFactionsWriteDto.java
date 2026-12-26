/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The new commander factions of a user profile (ADR-056).
 *
 * @param version  the version of the profile the caller read; {@code null} skips the check.
 * @param factions the slugs of the factions; an empty list clears them. Required.
 */
public record UserProfileCommanderFactionsWriteDto(Integer version, List<String> factions) {
}
