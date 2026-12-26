/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads the id of the shared user profile from the authorities of an authentication (ADR-056, ADR-064). Only
 * torg-security creates the authority, at the OIDC login, for a bearer token, and for an API key; it is recognized by its
 * type, never by its text, so no group or scope of a token can pose as a profile.
 */
public final class SharedProfileAuthorities {
    private SharedProfileAuthorities() {
    }

    /**
     * @param authorities the authorities of an authentication.
     * @return the id of the active user profile of the caller; empty without profile and for a locked or closed
     *         profile, which owns no DCIS data and writes none (the shared pages of torg-security still serve its owner).
     */
    public static Optional<UUID> profileIdOf(final Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream()
                .filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast)
                .filter(UserProfileAuthority::active)
                .map(UserProfileAuthority::profileId)
                .findFirst();
    }
}
