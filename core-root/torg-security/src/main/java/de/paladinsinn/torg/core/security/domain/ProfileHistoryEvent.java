/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An event in the history of a user profile (ADR-064). The data names roles, key prefixes, and other technical facts
 * only, never a credential or contact data.
 *
 * @param id               the id of the event.
 * @param profileId        the profile the event belongs to.
 * @param creatorProfileId the profile of the user who caused the event; {@code null} for the system.
 * @param type             the type.
 * @param data             the details, at most {@value #MAX_DATA_LENGTH} characters; may be {@code null}.
 * @param created          the time of the event.
 */
public record ProfileHistoryEvent(UUID id, UUID profileId, UUID creatorProfileId, ProfileHistoryType type,
                                  String data, Instant created) {
    /** The longest data (column {@code data}). */
    public static final int MAX_DATA_LENGTH = 5000;

    /**
     * Validates the event and cuts the data to the maximum length.
     */
    public ProfileHistoryEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(created, "created");
        if (data != null && data.length() > MAX_DATA_LENGTH) {
            data = data.substring(0, MAX_DATA_LENGTH);
        }
    }

    /**
     * @param id        the id of the event.
     * @param profileId the profile.
     * @param creator   the profile of the user who caused the event; {@code null} for the system.
     * @param type      the type.
     * @param data      the details; may be {@code null}.
     * @param clock     the clock.
     * @return the event at the current time.
     */
    public static ProfileHistoryEvent of(final UUID id, final UUID profileId, final UUID creator,
                                         final ProfileHistoryType type, final String data, final Clock clock) {
        return new ProfileHistoryEvent(id, profileId, creator, type, data, clock.instant());
    }
}
