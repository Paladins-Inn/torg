/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.authentication.logout.SimpleUrlLogoutSuccessHandler;

/**
 * The target of {@code POST /logout} (ADR-007, ADR-064). After an OpenID Connect sign-in, the logout also ends the
 * session at the identity provider (RP-initiated logout): the browser goes to its end-session endpoint and comes back
 * to {@link #TARGET}. A sign-in with a DriveThruRPG API key, and a Torg Codex without SSO, go to {@link #TARGET}
 * directly.
 */
final class CodexLogoutSuccess {
    /** The page after the logout. The identity provider must allow it as post-logout redirect URI. */
    static final String TARGET = "/login?logout";

    private CodexLogoutSuccess() {
    }

    /**
     * @param registrations the client registrations of the OpenID Connect sign-in, or {@code null} without SSO
     * @return the logout success handler
     */
    static LogoutSuccessHandler handler(final ClientRegistrationRepository registrations) {
        if (registrations == null) {
            SimpleUrlLogoutSuccessHandler local = new SimpleUrlLogoutSuccessHandler();
            local.setDefaultTargetUrl(TARGET);
            return local;
        }
        OidcClientInitiatedLogoutSuccessHandler oidc = new OidcClientInitiatedLogoutSuccessHandler(registrations);
        oidc.setPostLogoutRedirectUri("{baseUrl}" + TARGET);
        oidc.setDefaultTargetUrl(TARGET);
        return oidc;
    }
}
