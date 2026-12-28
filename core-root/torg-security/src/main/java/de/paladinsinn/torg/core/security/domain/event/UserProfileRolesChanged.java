/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The stored roles of a user profile changed (ADR-056, ADR-064). The use case publishes it in the transaction of the
 * change, after the profile was stored; a listener that fails rolls the change back.
 *
 * @param profileId      the id of the profile.
 * @param before         the roles before the change.
 * @param after          the roles after the change.
 * @param cause          what changed the roles.
 * @param actorProfileId the profile of the user who changed them; {@code null} for the system.
 * @param occurredAt     the time of the change.
 * @param userNameChanged whether the same login brought a new user name, for the history (ADR-053); the event names no
 *                       user name.
 */
public record UserProfileRolesChanged(UUID profileId, Set<String> before, Set<String> after, RoleChangeCause cause,
                                      UUID actorProfileId, Instant occurredAt, boolean userNameChanged) implements UserProfileEvent {
    /**
     * Validates the event and copies the roles.
     */
    public UserProfileRolesChanged {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(cause, "cause");
        Objects.requireNonNull(occurredAt, "occurredAt");
        before = before == null ? Set.of() : Set.copyOf(before);
        after = after == null ? Set.of() : Set.copyOf(after);
    }

    /**
     * A change of the roles alone.
     *
     * @param profileId      the id of the profile.
     * @param before         the roles before the change.
     * @param after          the roles after the change.
     * @param cause          what changed the roles.
     * @param actorProfileId the profile of the user who changed them; {@code null} for the system.
     * @param occurredAt     the time of the change.
     */
    public UserProfileRolesChanged(final UUID profileId, final Set<String> before, final Set<String> after,
                                   final RoleChangeCause cause, final UUID actorProfileId, final Instant occurredAt) {
        this(profileId, before, after, cause, actorProfileId, occurredAt, false);
    }

    /**
     * @return the roles that the profile got, sorted.
     */
    public Set<String> granted() {
        Set<String> result = new TreeSet<>(after);
        result.removeAll(before);
        return result;
    }

    /**
     * @return the roles that the profile lost, sorted.
     */
    public Set<String> revoked() {
        Set<String> result = new TreeSet<>(before);
        result.removeAll(after);
        return result;
    }

    /**
     * @param role a role.
     * @return {@code true} if the profile held the role before the change and does not hold it afterwards.
     */
    public boolean lost(final String role) {
        return before.contains(role) && !after.contains(role);
    }
}
