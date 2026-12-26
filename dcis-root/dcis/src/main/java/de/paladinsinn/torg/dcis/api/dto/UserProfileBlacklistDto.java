/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The blacklist of a user profile, a sub-resource of the DCIS below the shared profile (ADR-056, ADR-064).
 *
 * @param version   the version of the profile, sent back by a change.
 * @param blacklist the blocked profiles: first the ones the caller may see, ordered by name, then the others by id.
 */
public record UserProfileBlacklistDto(Integer version, List<BlacklistedProfileDto> blacklist) {
}
