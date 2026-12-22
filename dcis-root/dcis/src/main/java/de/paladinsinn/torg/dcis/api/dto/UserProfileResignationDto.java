/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The resignation of a role of the own user profile (ADR-056): the holder resigns {@code JUDGE} or {@code ORGA}.
 *
 * @param version the version the caller read; {@code null} skips the check for a concurrent change.
 * @param role    the name of the role to resign, {@code JUDGE} or {@code ORGA}.
 */
public record UserProfileResignationDto(
        Integer version,
        String role
) {
}
