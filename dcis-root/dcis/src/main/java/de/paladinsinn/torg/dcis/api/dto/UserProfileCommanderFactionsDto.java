/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The factions for which a commander runs missions and notes to operatives, a sub-resource of the DCIS below the shared
 * profile (ADR-056, ADR-064).
 *
 * @param version  the version of the profile, sent back by a change.
 * @param factions the slugs of the factions, sorted; empty for a profile without the role {@code COMMANDER}.
 */
public record UserProfileCommanderFactionsDto(Integer version, List<String> factions) {
}
