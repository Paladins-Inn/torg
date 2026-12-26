/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.springframework.security.core.GrantedAuthority;

import java.util.Objects;
import java.util.UUID;

/**
 * Carries the id of the user profile of the caller in the authentication (ADR-056, ADR-064). Only the shared security
 * function creates it: the login mapper of the web UI ({@link UserProfileLoginAuthoritiesMapper}), the converter of
 * bearer tokens ({@link RoleGroupJwtAuthenticationConverter}), and the authentication of API keys
 * ({@link ApiKeyAuthenticationToken}). {@link SecurityCallerFactory} recognizes it by its type, never by the text of the
 * authority, so no group or scope of a token can pose as a profile.
 *
 * @param profileId the id of the user profile of the caller.
 */
public record UserProfileAuthority(UUID profileId) implements GrantedAuthority {
    /** The text of the authority; it names no profile, and no role check matches it. */
    public static final String AUTHORITY = "TORG_USER_PROFILE";

    /**
     * Validates the authority.
     *
     * @param profileId the id of the user profile of the caller.
     */
    public UserProfileAuthority {
        Objects.requireNonNull(profileId, "profileId");
    }

    @Override
    public String getAuthority() {
        return AUTHORITY;
    }
}
