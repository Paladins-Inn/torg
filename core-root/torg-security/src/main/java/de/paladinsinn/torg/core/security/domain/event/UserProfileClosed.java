/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * A user profile was closed (data protection concept, ADR-064): it signs in without roles from now on. The use case
 * publishes it in the transaction of the closing, after the profile was stored.
 *
 * @param profileId      the id of the profile.
 * @param roles          the roles that the profile held when it was closed; it keeps them stored.
 * @param actorProfileId the profile of the user who closed it; {@code null} for the system.
 * @param occurredAt     the time of the closing.
 */
public record UserProfileClosed(UUID profileId, Set<String> roles, UUID actorProfileId, Instant occurredAt)
        implements UserProfileEvent {
    /**
     * Validates the event and copies the roles.
     */
    public UserProfileClosed {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
