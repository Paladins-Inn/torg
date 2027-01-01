/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;
import org.springframework.security.authentication.AbstractAuthenticationToken;

import java.io.Serial;
/**
 * Spring Security token for DriveThruRPG API-key based authentication.
 * Unauthenticated: principal = raw API key (String).
 * Authenticated: principal = DriveThruUserDetails, credentials cleared.
 *
 * <p>Stored in the HTTP session: the fixed {@code serialVersionUID} keeps stored sessions readable across releases
 * (ADR-027).</p>
 *
 * <p>It is the {@link DriveThruReaderAuthentication} of the sign-in with the DriveThruRPG key.</p>
 */
public class ApiKeyAuthenticationToken extends AbstractAuthenticationToken implements DriveThruReaderAuthentication {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Object principal;
    private Object credentials;
    /**
     * Creates an unauthenticated token carrying a raw API key.
     *
     * @param apiKey the raw API key
     * @return the unauthenticated token
     */
    public static ApiKeyAuthenticationToken unauthenticated(final String apiKey) {
        return new ApiKeyAuthenticationToken(apiKey, apiKey);
    }
    /**
     * Creates an authenticated token for a DriveThruRPG user.
     *
     * @param userDetails the authenticated user
     * @return the authenticated token
     */
    public static ApiKeyAuthenticationToken authenticated(final DriveThruUserDetails userDetails) {
        final ApiKeyAuthenticationToken token = new ApiKeyAuthenticationToken(userDetails, null);
        token.setAuthenticated(true);
        return token;
    }
    // Explicit constructor: it passes the authorities of the principal to super(...), which Lombok cannot express.
    private ApiKeyAuthenticationToken(final Object principal, final Object credentials) {
        super(principal instanceof DriveThruUserDetails ud ? ud.getAuthorities() : null);
        this.principal   = principal;
        this.credentials = credentials;
    }
    @Override
    public Object getPrincipal() {
        return principal;
    }

    @Override
    public Object getCredentials() {
        return credentials;
    }
    @Override
    public DriveThruUserDetails readerDetails() {
        return principal instanceof DriveThruUserDetails details ? details : null;
    }

    @Override
    public ApiKeyAuthenticationToken withReaderDetails(final DriveThruUserDetails details) {
        return authenticated(details);
    }

    @Override
    public void eraseCredentials() {
        super.eraseCredentials();
        credentials = null;
    }
}
