/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The name of a user profile changed (ADR-064). The use case publishes it in the transaction of the change, after the
 * profile was stored. It carries the id and the new name of the profile only; the other changed fields stay inside
 * {@code torg-security}.
 *
 * @param profileId      the id of the profile.
 * @param name           the new name of the user; {@code null} if it was removed.
 * @param actorProfileId the profile of the user who changed it; {@code null} for the system.
 * @param occurredAt     the time of the change.
 */
public record UserProfileRenamed(UUID profileId, String name, UUID actorProfileId, Instant occurredAt)
        implements UserProfileEvent {
    /**
     * Validates the event.
     */
    public UserProfileRenamed {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
