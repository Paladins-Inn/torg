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
 * @param purgeAfter     the end of the retention, for the history (ADR-053); it never leaves the application.
 */
public record UserProfileClosed(UUID profileId, Set<String> roles, UUID actorProfileId, Instant occurredAt,
                                Instant purgeAfter) implements UserProfileEvent {
    /**
     * Validates the event and copies the roles.
     */
    public UserProfileClosed {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /**
     * A closing without the end of the retention.
     *
     * @param profileId      the id of the profile.
     * @param roles          the roles that the profile held when it was closed.
     * @param actorProfileId the profile of the user who closed it; {@code null} for the system.
     * @param occurredAt     the time of the closing.
     */
    public UserProfileClosed(final UUID profileId, final Set<String> roles, final UUID actorProfileId,
                             final Instant occurredAt) {
        this(profileId, roles, actorProfileId, occurredAt, null);
    }
}
