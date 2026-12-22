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
 */
public record UserProfileChanges(Integer version, String name, boolean publiclyVisible, Set<UUID> blacklist) {
    /**
     * Normalizes the blacklist.
     *
     * @param version         the version the user opened.
     * @param name            the new name.
     * @param publiclyVisible whether the profile is visible to everyone.
     * @param blacklist       the ids of the blocked profiles.
     */
    public UserProfileChanges {
        blacklist = blacklist == null ? Set.of() : Set.copyOf(blacklist);
    }
}
