/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Carries the id of the user profile of the caller in the authentication (ADR-056, ADR-064). Only the shared security
 * function creates it: the login mapper of the web UI ({@link UserProfileLoginAuthoritiesMapper}), the converter of
 * bearer tokens ({@link RoleGroupJwtAuthenticationConverter}), and the authentication of API keys
 * ({@link ApiKeyAuthenticationToken}). {@link SecurityCallerFactory} recognizes it by its type, never by the text of the
 * authority, so no group or scope of a token can pose as a profile.
 * <p>
 * A locked or closed profile still signs in with this authority, so that its owner reaches the own profile and restores
 * it; it then carries {@code active = false}. An application gives such a caller no ownership of its own data.
 *
 * @param profileId the id of the user profile of the caller.
 * @param active    whether the profile is active (neither locked nor closed) at the sign-in.
 */
public record UserProfileAuthority(UUID profileId, boolean active) implements GrantedAuthority {
    /** The text of the authority; it names no profile, and no role check matches it. */
    public static final String AUTHORITY = "TORG_USER_PROFILE";

    /**
     * Validates the authority.
     *
     * @param profileId the id of the user profile of the caller.
     * @param active    whether the profile is active at the sign-in.
     */
    public UserProfileAuthority {
        Objects.requireNonNull(profileId, "profileId");
    }

    /**
     * The authority of an active profile.
     *
     * @param profileId the id of the user profile of the caller.
     */
    public UserProfileAuthority(final UUID profileId) {
        this(profileId, true);
    }

    /**
     * @param authorities the authorities of an authentication.
     * @return the ID of the active user profile of the caller; empty without a profile and for a locked or closed profile,
     *         which owns no data of the application.
     */
    public static Optional<UUID> activeProfileId(final Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .filter(UserProfileAuthority::active).map(UserProfileAuthority::profileId).findFirst();
    }

    @Override
    public String getAuthority() {
        return AUTHORITY;
    }
}
