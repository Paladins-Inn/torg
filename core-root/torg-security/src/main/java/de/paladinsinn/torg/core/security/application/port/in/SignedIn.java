/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The result of a login (ADR-064): the profile, its roles, and whether it is active.
 *
 * @param profileId the id of the profile.
 * @param roles     the roles of the profile.
 * @param active    {@code false} if the profile is locked or closed: the login grants no role of the profile.
 */
public record SignedIn(UUID profileId, Set<String> roles, boolean active) {
    /**
     * Validates the result and copies the roles.
     */
    public SignedIn {
        Objects.requireNonNull(profileId, "profileId");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
