/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An administrator locked a user profile (ADR-064). The event stays inside the application: its replica forgets the
 * remembered roles of the profile.
 *
 * @param profileId      the id of the locked profile.
 * @param actorProfileId the profile of the administrator; {@code null} for a caller without profile.
 * @param occurredAt     the time of the lock.
 */
public record UserProfileLocked(UUID profileId, UUID actorProfileId, Instant occurredAt) implements UserProfileEvent {
    /**
     * Validates the event.
     */
    public UserProfileLocked {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
