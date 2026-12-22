/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The result of a sign-in (ADR-056): the user profile of the user and the roles of the profile.
 *
 * @param profileId the id of the user profile; it decides the ownership of the data of the user.
 * @param roles     the roles of the profile: the roles of the login known to the DCIS, plus {@code HANDLER} for a
 *                  profile that the web login creates.
 */
public record SignedIn(UUID profileId, Set<UserRole> roles) {
    /**
     * Validates and normalizes the result.
     *
     * @param profileId the id of the user profile.
     * @param roles     the roles of the profile.
     */
    public SignedIn {
        Objects.requireNonNull(profileId, "profileId");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
