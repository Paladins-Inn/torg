/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The purge deleted a closed user profile after its retention (data protection concept, ADR-064). The use case
 * publishes one event per deleted profile in the transaction of the purge. It carries the id of the profile only.
 *
 * @param profileId  the id of the deleted profile.
 * @param occurredAt the time of the purge.
 */
public record UserProfileDeleted(UUID profileId, Instant occurredAt) implements UserProfileEvent {
    /**
     * Validates the event.
     */
    public UserProfileDeleted {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }

    /**
     * @return {@code null}: the system purges the profiles.
     */
    @Override
    public UUID actorProfileId() {
        return null;
    }
}
