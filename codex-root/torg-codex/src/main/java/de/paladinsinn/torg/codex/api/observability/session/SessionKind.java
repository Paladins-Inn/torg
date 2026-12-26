/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Classification of one session by the one security context kept in it (ADR-064): a sign-in with the DriveThruRPG key
 * or an OpenID Connect sign-in.
 *
 * @param apiKey the context holds a DriveThruRPG sign-in ({@link ApiKeyAuthenticationToken})
 * @param oidc   the context holds an authenticated OpenID Connect sign-in
 */
public record SessionKind(boolean apiKey, boolean oidc) {

    /** Session attribute of the security context. */
    public static final String READER_CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

    /** Classifies a session from its context attribute; attributes of foreign types are ignored. */
    public static SessionKind of(final Object context) {
        final Authentication authentication = context instanceof SecurityContext c ? c.getAuthentication() : null;
        return new SessionKind(authentication instanceof ApiKeyAuthenticationToken,
                authentication instanceof OAuth2AuthenticationToken oidc && oidc.isAuthenticated());
    }

    /** A session without any sign-in. */
    public boolean freeTier() {
        return !apiKey && !oidc;
    }
}
