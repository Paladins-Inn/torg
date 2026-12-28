/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A user changed a profile, its connections, its keys, or its history (ADR-064). The kind of the change is the type of
 * its history event. The changes with an event of their own are {@link UserProfileRolesChanged} and
 * {@link UserProfileClosed}; a new name publishes {@link UserProfileRenamed} in addition.
 *
 * @param profileId      the id of the profile.
 * @param change         the kind of the change.
 * @param actorProfileId the profile of the user who made the change; {@code null} for the system.
 * @param occurredAt     the time of the change.
 */
public record UserProfileChanged(UUID profileId, ProfileHistoryType change, UUID actorProfileId, Instant occurredAt)
        implements UserProfileEvent {
    /**
     * Validates the event.
     */
    public UserProfileChanged {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
