/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

/**
 * Shared, deterministic editorial identity-provider configuration for the editorial security tests. All values
 * describe a fictitious Keycloak realm; no network access is ever made with them.
 */
final class EditorialSecurityFixtures {
    static final String ISSUER = "https://idp.example.test/realms/torg";
    static final String TOKEN_URI = ISSUER + "/protocol/openid-connect/token";
    static final String AUTHORIZATION_URI = ISSUER + "/protocol/openid-connect/auth";
    static final String BROWSER_CLIENT = "codex-admin";
    static final String AUDIENCE = "codex-api";
    static final String PROTECTION_SECRET = "protection-secret";
    static final String SUBJECT = "editor-subject";
    static final String REDIRECT = "{baseUrl}/admin/login/oauth2/code/editorial";
    static final long MINUTE = 60;
    static final long LIFETIME = 300;
    static final long LONG_AGO = 600;

    private EditorialSecurityFixtures() {
    }

    static ClientRegistration browser(Consumer<ClientRegistration.Builder> customizer) {
        var builder = ClientRegistration.withRegistrationId("editorial")
                .clientId(BROWSER_CLIENT).clientSecret("browser-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(REDIRECT).scope("openid", "profile")
                .authorizationUri(AUTHORIZATION_URI).tokenUri(TOKEN_URI).issuerUri(ISSUER)
                .userNameAttributeName("sub");
        customizer.accept(builder);
        return builder.build();
    }

    static ClientRegistration browser() {
        return browser(b -> { });
    }

    static ClientRegistration protection(Consumer<ClientRegistration.Builder> customizer) {
        var builder = ClientRegistration.withRegistrationId("editorial-protection")
                .clientId(AUDIENCE).clientSecret(PROTECTION_SECRET)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri(TOKEN_URI).issuerUri(ISSUER);
        customizer.accept(builder);
        return builder.build();
    }

    static ClientRegistration protection() {
        return protection(b -> { });
    }

    static OAuth2ResourceServerProperties.Jwt jwtProperties(String issuer, List<String> audiences) {
        var properties = new OAuth2ResourceServerProperties.Jwt();
        properties.setIssuerUri(issuer);
        properties.setAudiences(audiences);
        return properties;
    }

    static OAuth2ResourceServerProperties.Jwt jwtProperties() {
        return jwtProperties(ISSUER, List.of(AUDIENCE));
    }

    static EditorialProvider provider(JwtDecoder decoder) {
        return new EditorialProvider(browser(), protection(), jwtProperties(), decoder);
    }

    /** A valid editorial access credential; the customizer may break single properties. */
    static Jwt accessToken(Consumer<Jwt.Builder> customizer) {
        var builder = Jwt.withTokenValue("access-token").header("alg", "RS256")
                .issuer(ISSUER).subject(SUBJECT).audience(List.of(AUDIENCE))
                .issuedAt(Instant.now().minusSeconds(MINUTE)).expiresAt(Instant.now().plusSeconds(LIFETIME))
                .claim("typ", "Bearer").claim("preferred_username", "editor");
        customizer.accept(builder);
        return builder.build();
    }

    static Jwt accessToken() {
        return accessToken(b -> { });
    }

    static OidcIdToken idToken(Instant expiresAt) {
        return OidcIdToken.withTokenValue("id-token").issuer(ISSUER).subject(SUBJECT)
                .audience(List.of(BROWSER_CLIENT)).claim("preferred_username", "editor")
                .issuedAt(expiresAt.minusSeconds(LONG_AGO)).expiresAt(expiresAt).build();
    }

    static List<GrantedAuthority> roles(String... roles) {
        return java.util.Arrays.stream(roles).map(r -> (GrantedAuthority) new SimpleGrantedAuthority(r)).toList();
    }

    static EditorialBrowserUser browserUser(Instant deadline, String... roles) {
        return new EditorialBrowserUser(roles(roles), idToken(deadline.plusSeconds(MINUTE)), "browser-access", deadline);
    }

    /** One minute from now. */
    static Instant soon() {
        return Instant.now().plusSeconds(MINUTE);
    }

    /** Ten minutes ago. */
    static Instant longAgo() {
        return Instant.now().minusSeconds(LONG_AGO);
    }

    static OAuth2AuthenticationToken browserLogin(Instant deadline, String... roles) {
        var user = browserUser(deadline, roles);
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), "editorial");
    }
}
