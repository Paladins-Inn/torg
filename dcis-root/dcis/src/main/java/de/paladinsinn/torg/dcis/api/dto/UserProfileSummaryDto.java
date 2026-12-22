/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A user profile in a list (ADR-056). It carries no personal data beyond the name and the roles.
 *
 * @param id              the id.
 * @param name            the name of the profile.
 * @param roles           the roles in the order of {@code UserRole}; always with {@code HANDLER}.
 * @param publiclyVisible whether everyone may see the profile.
 * @param deleted         whether the profile is deactivated.
 * @param deletedAt       when the profile was deactivated; only present for deactivated profiles.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserProfileSummaryDto(
        UUID id,
        String name,
        List<String> roles,
        boolean publiclyVisible,
        boolean deleted,
        OffsetDateTime deletedAt
) {
}
