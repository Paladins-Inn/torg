/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.editorial.EditorialSecurityConfig;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Classification of one session by the two security contexts kept in it.
 *
 * @param apiKey the reader context holds an {@link ApiKeyAuthenticationToken}
 * @param oidc   the editorial context holds an authenticated, non-anonymous authentication
 */
public record SessionKind(boolean apiKey, boolean oidc) {

    /** Session attribute of the reader security context. */
    public static final String READER_CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

    /** Session attribute of the editorial security context. */
    public static final String EDITORIAL_CONTEXT_KEY = EditorialSecurityConfig.EDITORIAL_CONTEXT_KEY;

    /** Classifies a session from its two context attributes; attributes of foreign types are ignored. */
    public static SessionKind of(final Object readerContext, final Object editorialContext) {
        final Authentication reader = authentication(readerContext);
        final Authentication editorial = authentication(editorialContext);
        return new SessionKind(reader instanceof ApiKeyAuthenticationToken,
                editorial != null && editorial.isAuthenticated() && !(editorial instanceof AnonymousAuthenticationToken));
    }

    /** A session without any sign-in. */
    public boolean freeTier() {
        return !apiKey && !oidc;
    }

    private static Authentication authentication(final Object context) {
        return context instanceof SecurityContext c ? c.getAuthentication() : null;
    }
}
