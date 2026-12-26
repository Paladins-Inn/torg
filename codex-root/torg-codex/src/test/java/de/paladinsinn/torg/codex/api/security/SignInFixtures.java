/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Synthetic sign-ins of the one security context of the Torg Codex (ADR-064). */
final class SignInFixtures {
    static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    static final String ISSUER = "https://issuer.example.test/realm";
    static final String SUBJECT = "synthetic-subject";

    private SignInFixtures() {
    }

    static OidcIdToken idToken(final Map<String, Object> extra) {
        Map<String, Object> claims = new HashMap<>(Map.of("sub", SUBJECT, "iss", ISSUER));
        claims.putAll(extra);
        return new OidcIdToken("id", Instant.now(), Instant.now().plusSeconds(60), claims);
    }

    static List<GrantedAuthority> authorities(final boolean withProfile, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
        }
        if (withProfile) {
            authorities.add(new UserProfileAuthority(PROFILE));
        }
        return authorities;
    }

    /** An OIDC sign-in of the browser with a profile. */
    static Authentication oidc(final String... roles) {
        return oidc(Map.of("preferred_username", "quinn"), true, roles);
    }

    static Authentication oidc(final Map<String, Object> claims, final boolean withProfile, final String... roles) {
        List<GrantedAuthority> authorities = authorities(withProfile, roles);
        return new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, idToken(claims)), authorities, "sso");
    }

    /** An OAuth2 sign-in that is no OIDC sign-in. */
    static Authentication plainOAuth2(final String... roles) {
        List<GrantedAuthority> authorities = authorities(true, roles);
        return new OAuth2AuthenticationToken(new DefaultOAuth2User(authorities, Map.of("sub", SUBJECT), "sub"),
                authorities, "sso");
    }

    /** A bearer token of the admin API with a profile. */
    static Authentication bearer(final String... roles) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(SUBJECT).claim("iss", ISSUER).build();
        return new JwtAuthenticationToken(jwt, authorities(true, roles), "quinn");
    }

    /** A profile API key of the admin API with roles of the catalogue, for example {@code chief-editor}. */
    static Authentication apiKey(final String... roles) {
        return new ApiKeyAuthenticationToken(new ApiKeySignIn(UUID.randomUUID(), "codex_", PROFILE, "quinn", ISSUER,
                SUBJECT, Set.of(roles), -1), CATALOGUE);
    }

    static final RoleCatalogue CATALOGUE = new RoleCatalogue(List.of("admin", "chief-editor"),
            Map.of("editors", "ROLE_EDITOR_"));

    static OidcUserAuthority oidcUserAuthority() {
        return new OidcUserAuthority(idToken(Map.of()));
    }
}
