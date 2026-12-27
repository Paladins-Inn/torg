/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.security.core.Authentication;

/**
 * The role of the administrators of Core Earth News (ADR-059, ADR-065): the group {@code /<parent>/admin} grants the
 * fixed role {@value #ROLE} of the role catalogue of {@code torg-security} with the authority {@value #AUTHORITY}. An
 * administrator maintains the system information and the user profiles and edits no article; the editor roles are
 * separate. A user profile with an inactive profile authority administrates nothing, even if the authority is left.
 */
public final class AdminRole {
    /** The fixed role in the role catalogue of {@code torg-security}. */
    public static final String ROLE = "admin";
    /** The authority of the role, the same as {@code torg.system-information.admin-authority}. */
    public static final String AUTHORITY = "ROLE_ADMIN";

    private AdminRole() {
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether the user is an administrator with an active profile.
     */
    public static boolean isHeldBy(final Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> AUTHORITY.equals(authority.getAuthority()))
                && authentication.getAuthorities().stream()
                        .noneMatch(authority -> authority instanceof UserProfileAuthority user && !user.active());
    }
}
