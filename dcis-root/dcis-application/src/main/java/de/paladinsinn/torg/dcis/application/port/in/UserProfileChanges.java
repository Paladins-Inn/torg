/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Set;
import java.util.UUID;

/**
 * The editable data of a user profile. Identity, email address, Discord ID, and roles are not part of it: the login
 * sets the identity, and only the role use cases change the roles.
 *
 * @param version         the version the user opened; {@code null} skips the check for a concurrent change.
 * @param name            the new name.
 * @param publiclyVisible whether the profile is visible to everyone.
 * @param blacklist       the ids of the profiles the user does not want to share a gaming session with.
 * @param timeZone        the IANA id of the time zone of the web UI (ADR-044); {@code null} keeps the stored zone.
 */
public record UserProfileChanges(Integer version, String name, boolean publiclyVisible, Set<UUID> blacklist,
                                 String timeZone) {
    /**
     * Normalizes the blacklist.
     *
     * @param version         the version the user opened.
     * @param name            the new name.
     * @param publiclyVisible whether the profile is visible to everyone.
     * @param blacklist       the ids of the blocked profiles.
     * @param timeZone        the IANA id of the time zone; {@code null} keeps the stored zone.
     */
    public UserProfileChanges {
        blacklist = blacklist == null ? Set.of() : Set.copyOf(blacklist);
    }

    // Explicit constructor: changes without a time zone (older callers, tests) keep the stored zone.
    public UserProfileChanges(final Integer version, final String name, final boolean publiclyVisible,
                              final Set<UUID> blacklist) {
        this(version, name, publiclyVisible, blacklist, null);
    }
}
