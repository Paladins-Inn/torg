/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Classification of a session by its one security context (ADR-064): a DriveThruRPG sign-in, an OpenID Connect
 * sign-in, or none.
 */
class SessionKindTest {

    static SecurityContext reader() {
        return new SecurityContextImpl(ApiKeyAuthenticationToken.unauthenticated("key"));
    }

    static SecurityContext oidc() {
        var authorities = AuthorityUtils.createAuthorityList("OIDC_USER");
        return new SecurityContextImpl(new OAuth2AuthenticationToken(
                new DefaultOAuth2User(authorities, Map.of("sub", "synthetic-subject"), "sub"), authorities, "sso"));
    }

    @Test
    void sessionWithoutContextIsFreeTier() {
        var kind = SessionKind.of(null);

        assertThat(kind.freeTier()).isTrue();
        assertThat(kind.apiKey()).isFalse();
        assertThat(kind.oidc()).isFalse();
    }

    @Test
    void contextWithApiKeyTokenIsApiKey() {
        var kind = SessionKind.of(reader());

        assertThat(kind.apiKey()).isTrue();
        assertThat(kind.oidc()).isFalse();
        assertThat(kind.freeTier()).isFalse();
    }

    @Test
    void contextWithOidcSignInIsOidc() {
        var kind = SessionKind.of(oidc());

        assertThat(kind.oidc()).isTrue();
        assertThat(kind.apiKey()).isFalse();
        assertThat(kind.freeTier()).isFalse();
    }

    @Test
    void foreignAttributeTypesAreIgnored() {
        assertThat(SessionKind.of("not a context").freeTier()).isTrue();
        assertThat(SessionKind.of(new SecurityContextImpl()).freeTier()).isTrue();
    }

    @Test
    void otherAndUnauthenticatedSignInsAreNeitherKind() {
        var anonymous = new SecurityContextImpl(new AnonymousAuthenticationToken("k", "anon",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        var password = new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated("u", null,
                AuthorityUtils.NO_AUTHORITIES));
        var oidc = (OAuth2AuthenticationToken) oidc().getAuthentication();
        oidc.setAuthenticated(false);

        assertThat(SessionKind.of(anonymous).freeTier()).isTrue();
        assertThat(SessionKind.of(password).freeTier()).isTrue();
        assertThat(SessionKind.of(new SecurityContextImpl(oidc)).oidc()).isFalse();
    }

    @Test
    void countsAccumulatePerKind() {
        var counts = SessionCounts.EMPTY
                .plus(new SessionKind(false, false))
                .plus(new SessionKind(true, false))
                .plus(new SessionKind(false, true));

        assertThat(counts).isEqualTo(new SessionCounts(3, 1, 1, 1));
    }
}
