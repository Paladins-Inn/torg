/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Set;
import java.util.UUID;

/**
 * Who sees and manages the API keys of a user profile (ADR-061, data protection concept): the owner creates, lists,
 * changes, and revokes the keys of the own profile; {@code JUDGE} and {@code ADMIN} list and revoke the keys of every
 * profile, but create none for another user and change neither its description, roles, nor expiry. Only
 * {@code ADMIN} changes the rate limit of a key, also of an own key. Nobody but the owner ever sees a secret, and only
 * once.
 */
public final class ApiKeyVisibility {
    /** The roles that list and revoke the keys of every profile. */
    public static final Set<String> MANAGER_ROLES = Set.of("JUDGE", "ADMIN");
    /** The role that changes the rate limit of a key. */
    public static final String RATE_LIMIT_ROLE = "ADMIN";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ApiKeyVisibility() {
    }

    /**
     * @param profileId the id of a user profile.
     * @param caller    the caller.
     * @return {@code true} if the caller lists and revokes the keys of the profile: its owner, a judge, or an admin.
     */
    public static boolean managesKeys(final UUID profileId, final OperativeCaller caller) {
        return caller.owns(profileId)
                || (!caller.isAnonymous() && caller.roles().stream().anyMatch(MANAGER_ROLES::contains));
    }

    /**
     * @param profileId the id of a user profile.
     * @param caller    the caller.
     * @return {@code true} if the caller creates keys for the profile: only its owner.
     */
    public static boolean createsKeys(final UUID profileId, final OperativeCaller caller) {
        return caller.owns(profileId);
    }

    /**
     * @param profileId the id of a user profile.
     * @param caller    the caller.
     * @return {@code true} if the caller changes the description, the roles, and the expiry of the keys of the
     *         profile: only its owner.
     */
    public static boolean editsKeys(final UUID profileId, final OperativeCaller caller) {
        return caller.owns(profileId);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller changes the rate limit of a key: a signed-in admin.
     */
    public static boolean limitsKeys(final OperativeCaller caller) {
        return !caller.isAnonymous() && caller.roles().contains(RATE_LIMIT_ROLE);
    }
}
