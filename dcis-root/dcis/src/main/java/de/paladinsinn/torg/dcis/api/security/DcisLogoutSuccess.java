/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;

/**
 * The target of the logout of the DCIS (ADR-007, ADR-056): the logout also ends the session at the identity provider
 * (RP-initiated logout). The browser goes to its end-session endpoint and comes back to the home page {@link #TARGET}.
 */
final class DcisLogoutSuccess {
    /** The page after the logout. The identity provider must allow it as post-logout redirect URI. */
    static final String TARGET = "/";

    private DcisLogoutSuccess() {
    }

    /**
     * @param registrations the client registrations of the OpenID Connect sign-in
     * @return the logout success handler
     */
    static LogoutSuccessHandler handler(final ClientRegistrationRepository registrations) {
        OidcClientInitiatedLogoutSuccessHandler oidc = new OidcClientInitiatedLogoutSuccessHandler(registrations);
        oidc.setPostLogoutRedirectUri("{baseUrl}" + TARGET);
        oidc.setDefaultTargetUrl(TARGET);
        return oidc;
    }
}
