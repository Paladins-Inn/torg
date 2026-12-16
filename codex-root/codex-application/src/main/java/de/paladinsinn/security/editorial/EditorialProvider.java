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
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.util.StringUtils;

import java.time.Instant;

/**
 * Selects the editorial registrations; signature, issuer and audiences are validated by Boot's decoder.
 */
@lombok.RequiredArgsConstructor
final class EditorialProvider {
    private final ClientRegistration browser;
    final ClientRegistration protection;
    private final OAuth2ResourceServerProperties.Jwt properties;
    private final JwtDecoder decoder;

    static EditorialProvider configuredProvider(ObjectProvider<ClientRegistrationRepository> clients, ObjectProvider<JwtDecoder> decoders,
                      OAuth2ResourceServerProperties resources) {
        var registrations = clients.getIfAvailable();
        return new EditorialProvider(registrations == null ? null : registrations.findByRegistrationId("editorial"),
                registrations == null ? null : registrations.findByRegistrationId("editorial-protection"),
                resources.getJwt(), decoders.getIfAvailable());
    }

    boolean configured() {
        return browser != null && protection != null && decoder != null
                && StringUtils.hasText(issuer()) && issuer().equals(browser.getProviderDetails().getIssuerUri())
                && issuer().equals(protection.getProviderDetails().getIssuerUri())
                && browser.getScopes().contains("openid") && !browser.getClientId().equals(audience())
                && browser.getRedirectUri().equals("{baseUrl}/admin/login/oauth2/code/editorial")
                && AuthorizationGrantType.AUTHORIZATION_CODE.equals(browser.getAuthorizationGrantType())
                && AuthorizationGrantType.CLIENT_CREDENTIALS.equals(protection.getAuthorizationGrantType())
                && StringUtils.hasText(browser.getClientSecret()) && StringUtils.hasText(protection.getClientSecret())
                && properties.getAudiences().contains(audience());
    }

    String audience() {
        return protection.getClientId();
    }

    String issuer() {
        return properties.getIssuerUri();
    }

    public ClientRegistration findByRegistrationId(String id) {
        return "editorial".equals(id) ? browser : null;
    }

    public Jwt decode(String token) {
        var jwt = decoder.decode(token);
        if (jwt.getExpiresAt() == null || !Instant.now().isBefore(jwt.getExpiresAt()) || jwt.getAudience() == null
                || !jwt.getAudience().contains(audience()) || !issuer().equals(jwt.getClaimAsString("iss"))
                || !StringUtils.hasText(jwt.getSubject()) || !"Bearer".equals(jwt.getClaims().get("typ"))) {
            throw new BadJwtException("Invalid editorial access credential");
        }
        return jwt;
    }
}
