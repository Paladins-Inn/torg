/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import org.springframework.security.core.GrantedAuthority;

import java.util.Objects;
import java.util.UUID;

/**
 * Carries the id of the user profile of the caller in the authentication (ADR-056). Only the DCIS creates it: the
 * login mapper of the web UI ({@link UserProfileSyncAuthoritiesMapper}) and the resolver of bearer tokens of the REST
 * API ({@link BearerTokenProfileResolver}). {@link OperativeCallerFactory} recognizes it by its type, never by the text
 * of the authority, so no group or scope of a token can pose as a profile.
 *
 * @param profileId the id of the user profile of the caller.
 */
public record UserProfileAuthority(UUID profileId) implements GrantedAuthority {
    /** The text of the authority; it names no profile, and no role check matches it. */
    public static final String AUTHORITY = "DCIS_USER_PROFILE";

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
