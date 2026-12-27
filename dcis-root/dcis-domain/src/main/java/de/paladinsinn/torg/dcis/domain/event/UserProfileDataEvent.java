/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.Objects;

/**
 * A change of the data that only the DCIS keeps of a user profile (ADR-053, ADR-056): the blacklist or the commander
 * factions. The history recorder writes its entries into the history of the shared profile, in the transaction of the
 * change. The event is not published to other systems: the published events of the user profiles carry the id and the
 * name only and come from the shared user profiles (ADR-003, ADR-064).
 *
 * @param change  the kind of change.
 * @param profile the user profile after the change.
 * @param history the history entries of the use case.
 * @author klenkes74
 * @since 4.1.0
 */
public record UserProfileDataEvent(DcisChange change, UserProfile profile, EventHistory history)
        implements HistoryEvent {
    /**
     * Validates the event.
     *
     * @param change  the kind of change.
     * @param profile the user profile after the change.
     * @param history the history entries.
     */
    public UserProfileDataEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(history, "history");
    }
}
