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
 * The first login of an identity created a user profile (ADR-064). The use case publishes it in the transaction of the
 * login, after the profile was stored. It carries the id and the name of the profile only, never the user name, a
 * contact, a key, or the OpenID Connect identity.
 *
 * @param profileId  the id of the new profile; it is also the acting profile.
 * @param name       the name of the user; {@code null} if the login named none.
 * @param roles      the roles of the new profile, for the history (ADR-053); they never leave the application.
 * @param occurredAt the time of the creation.
 */
public record UserProfileCreated(UUID profileId, String name, Set<String> roles, Instant occurredAt) implements UserProfileEvent {
    /**
     * Validates the event.
     */
    public UserProfileCreated {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        roles = Set.copyOf(roles);
    }

    /**
     * A new profile without roles.
     *
     * @param profileId  the id of the new profile.
     * @param name       the name of the user; {@code null} if the login named none.
     * @param occurredAt the time of the creation.
     */
    public UserProfileCreated(final UUID profileId, final String name, final Instant occurredAt) {
        this(profileId, name, Set.of(), occurredAt);
    }

    /**
     * @return the id of the new profile: the user created the own profile with the login.
     */
    @Override
    public UUID actorProfileId() {
        return profileId;
    }
}
