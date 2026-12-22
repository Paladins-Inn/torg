/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserRole;

/**
 * The filter of the list of user profiles.
 *
 * @param role           only profiles with this role; {@code null} for all roles.
 * @param includeDeleted whether deactivated profiles are listed too ({@code JUDGE} and {@code ADMIN} only).
 */
public record UserProfileFilter(UserRole role, boolean includeDeleted) {
    /**
     * @return the filter without restriction: all roles, active profiles only.
     */
    public static UserProfileFilter all() {
        return new UserProfileFilter(null, false);
    }
}
