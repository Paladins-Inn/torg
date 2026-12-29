/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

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
        return profileId != null && profiles().anyMatch(profileId::equals);
    }

    /**
     * @return the id of the profile of the current user; empty without a sign-in, and for a sign-in without a profile.
     */
    public static Optional<UUID> id() {
        return profiles().findFirst();
    }

    private static Stream<UUID> profiles() {
        return Stream.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .flatMap(authentication -> authentication.getAuthorities().stream())
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .map(UserProfileAuthority::profileId);
    }
}
