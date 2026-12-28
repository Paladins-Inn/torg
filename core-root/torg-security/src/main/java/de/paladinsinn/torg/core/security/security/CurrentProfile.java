/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

/**
 * The user profile of the sign-in in the security context of the current thread.
 */
public final class CurrentProfile {
    private CurrentProfile() {
    }

    /**
     * @param profileId the id of a profile, for example of the user who caused an event; may be {@code null}.
     * @return whether the current user signed in with this profile.
     */
    public static boolean is(final UUID profileId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return profileId != null && authentication != null && authentication.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .anyMatch(own -> profileId.equals(own.profileId()));
    }
}
