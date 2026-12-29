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
 * only, never a credential or contact data; a manual entry ({@link ProfileHistoryType#NOTE}) carries the text of its
 * author. The visibility decides who reads the event (ADR-053).
 *
 * @param id               the id of the event.
 * @param profileId        the profile the event belongs to.
 * @param creatorProfileId the profile of the user who caused the event; {@code null} for the system.
 * @param type             the type.
 * @param data             the details, at most {@value #MAX_DATA_LENGTH} characters; may be {@code null}.
 * @param created          the time of the event.
 * @param visibility       who reads the event; {@code null} for the visibility of the type.
 * @param revision         the revision of the change in the change log (ADR-066); {@code null} if there is none.
 */
public record ProfileHistoryEvent(UUID id, UUID profileId, UUID creatorProfileId, ProfileHistoryType type,
                                  String data, Instant created, HistoryVisibility visibility, Long revision) {
    /** The longest data (column {@code data}). */
    public static final int MAX_DATA_LENGTH = 5000;

    /**
     * Validates the event, cuts the data to the maximum length, and takes the visibility of the type if none is given.
     */
    public ProfileHistoryEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(created, "created");
        if (data != null && data.length() > MAX_DATA_LENGTH) {
            // Never between the two halves of a character: the database refuses one half.
            data = data.substring(0, Character.isHighSurrogate(data.charAt(MAX_DATA_LENGTH - 1)) ? MAX_DATA_LENGTH - 1
                    : MAX_DATA_LENGTH);
        }
        if (visibility == null) {
            visibility = type.defaultVisibility();
        }
    }

    /**
     * An event without a revision.
     *
     * @param id               the id of the event.
     * @param profileId        the profile the event belongs to.
     * @param creatorProfileId the profile of the user who caused the event; {@code null} for the system.
     * @param type             the type.
     * @param data             the details; may be {@code null}.
     * @param created          the time of the event.
     * @param visibility       who reads the event; {@code null} for the visibility of the type.
     */
    public ProfileHistoryEvent(final UUID id, final UUID profileId, final UUID creatorProfileId,
                               final ProfileHistoryType type, final String data, final Instant created,
                               final HistoryVisibility visibility) {
        this(id, profileId, creatorProfileId, type, data, created, visibility, null);
    }

    /**
     * An event with the visibility of its type.
     *
     * @param id               the id of the event.
     * @param profileId        the profile the event belongs to.
     * @param creatorProfileId the profile of the user who caused the event; {@code null} for the system.
     * @param type             the type.
     * @param data             the details; may be {@code null}.
     * @param created          the time of the event.
     */
    public ProfileHistoryEvent(final UUID id, final UUID profileId, final UUID creatorProfileId,
                               final ProfileHistoryType type, final String data, final Instant created) {
        this(id, profileId, creatorProfileId, type, data, created, null);
    }

    /**
     * @param id        the id of the event.
     * @param profileId the profile.
     * @param creator   the profile of the user who caused the event; {@code null} for the system.
     * @param type      the type.
     * @param data      the details; may be {@code null}.
     * @param clock     the clock.
     * @return the event at the current time, with the visibility of its type.
     */
    public static ProfileHistoryEvent of(final UUID id, final UUID profileId, final UUID creator,
                                         final ProfileHistoryType type, final String data, final Clock clock) {
        return new ProfileHistoryEvent(id, profileId, creator, type, data, clock.instant(), null);
    }

    /**
     * @return a copy without the creator, for a reader who may not see it (ADR-053).
     */
    public ProfileHistoryEvent withoutCreator() {
        return new ProfileHistoryEvent(id, profileId, null, type, data, created, visibility, revision);
    }
}
