/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.util.StringUtils;

/**
 * Selects the OIDC registration {@value #REGISTRATION} of the profile {@code sso} (ADR-007, ADR-025). Spring Boot's
 * decoder validates signature, issuer, audiences, and lifetime of the bearer tokens, as in the DCIS.
 */
@lombok.RequiredArgsConstructor
class EditorialProvider {
    /** The registration id of the sign-in, as in the DCIS. */
    static final String REGISTRATION = "sso";
    /** The callback of the sign-in below the admin surface. */
    static final String REDIRECT_URI = "{baseUrl}/admin/login/oauth2/code/" + REGISTRATION;

    private final ClientRegistration browser;
    private final OAuth2ResourceServerProperties.Jwt properties;
    private final JwtDecoder decoder;

    static EditorialProvider configuredProvider(ObjectProvider<ClientRegistrationRepository> clients, ObjectProvider<JwtDecoder> decoders,
                      OAuth2ResourceServerProperties resources) {
        var registrations = clients.getIfAvailable();
        return new EditorialProvider(registrations == null ? null : registrations.findByRegistrationId(REGISTRATION),
                resources.getJwt(), decoders.getIfAvailable());
    }

    boolean configured() {
        return browser != null && decoder != null
                && StringUtils.hasText(issuer()) && issuer().equals(browser.getProviderDetails().getIssuerUri())
                && browser.getScopes().contains("openid")
                && browser.getRedirectUri().equals(REDIRECT_URI)
                && AuthorizationGrantType.AUTHORIZATION_CODE.equals(browser.getAuthorizationGrantType())
                && StringUtils.hasText(browser.getClientSecret())
                && properties.getAudiences().stream().anyMatch(StringUtils::hasText);
    }

    String issuer() {
        return properties.getIssuerUri();
    }

    public ClientRegistration findByRegistrationId(String id) {
        return REGISTRATION.equals(id) ? browser : null;
    }

    /** Decodes and validates a bearer token with Spring Boot's decoder. */
    public Jwt decode(String token) {
        return decoder.decode(token);
    }
}
