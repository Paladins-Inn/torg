/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.List;

/**
 * Shared test fixtures for the {@code de.paladinsinn.security} package.
 */
final class SecurityTestFixtures {

    static final String ACCESS_TOKEN = "access-jwt";
    static final String CUSTOMER_ID = "424242";
    static final String CORE = "core-rulebook";
    static final String AYSLE = "sourcebook-aysle";
    static final String NILE = "sourcebook-nile";

    private SecurityTestFixtures() {
    }

    /**
     * Creates a key-free token with an access token and the given customer id.
     *
     * @param customerId customer id or {@code null}
     * @return token
     */
    static DrivethruToken token(final String customerId) {
        DrivethruToken token = new DrivethruToken();
        token.setAccessToken(ACCESS_TOKEN);
        token.setCustomerId(customerId);
        return token;
    }

    /**
     * Builds an authenticated API-key token owning the given publications.
     *
     * @param owned owned codex ids
     * @return authenticated token
     */
    static ApiKeyAuthenticationToken authenticated(final String... owned) {
        return ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(token(CUSTOMER_ID), List.of(owned)));
    }

    /**
     * Maps authorities to their string names.
     *
     * @param authorities granted authorities
     * @return authority names in order
     */
    static List<String> names(final Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream().map(GrantedAuthority::getAuthority).toList();
    }
}
