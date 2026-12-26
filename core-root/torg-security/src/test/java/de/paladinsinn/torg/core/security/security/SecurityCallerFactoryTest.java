/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The caller of the use cases from the Spring Security authentication (ADR-064), adapted from the DCIS test
 * {@code OperativeCallerFactoryTest}. All identities are synthetic.
 */
class SecurityCallerFactoryTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
    private final SecurityCallerFactory factory = new SecurityCallerFactory(Fixtures.catalogue());

    @Test
    void theRolesAreTheRolesOfTheCatalogueOnly() {
        GrantedAuthority withoutName = () -> null;
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("tester42", "n/a", List.of(
                new SimpleGrantedAuthority("ROLE_CHIEF_EDITOR"),
                new SimpleGrantedAuthority("ROLE_EDITOR_SYN-A"),
                new SimpleGrantedAuthority("ROLE_SYN-OWNED-CODEX"),
                new SimpleGrantedAuthority("SCOPE_openid"),
                withoutName));

        SecurityCaller caller = factory.from(authentication);

        assertThat(caller.roles()).containsExactlyInAnyOrder(Fixtures.CHIEF, Fixtures.EDITOR_A);
        assertThat(caller.profileId()).isNull();
        assertThat(caller.isAnonymous()).as("a principal without claims has no identity").isTrue();
    }

    @Test
    void missingAnonymousOrUnauthenticatedMeansAnonymousCaller() {
        TestingAuthenticationToken unauthenticated = new TestingAuthenticationToken("tester42", "n/a", "ROLE_ADMIN");
        unauthenticated.setAuthenticated(false);

        assertThat(factory.from(null)).isEqualTo(SecurityCaller.anonymous());
        assertThat(factory.from(new AnonymousAuthenticationToken("key", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))))).isEqualTo(SecurityCaller.anonymous());
        assertThat(factory.from(unauthenticated)).isEqualTo(SecurityCaller.anonymous());
    }

    @Test
    void theIdentityComesFromTheClaimsOfThePrincipal() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").issuer("https://sso.example.invalid/realms/syn")
                .subject("sub-syn").build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt, List.of(
                new SimpleGrantedAuthority("ROLE_ADMIN"), new UserProfileAuthority(PROFILE)));

        SecurityCaller caller = factory.from(authentication);

        assertThat(caller.hasIdentity("https://sso.example.invalid/realms/syn", "sub-syn")).isTrue();
        assertThat(caller.owns(PROFILE)).isTrue();
        assertThat(caller.roles()).containsExactly(Fixtures.ADMIN);
    }

    @Test
    void anAuthorityStringNamedLikeTheProfileAuthorityGivesNoProfile() {
        TestingAuthenticationToken forged = new TestingAuthenticationToken("tester42", "n/a", List.of(
                new SimpleGrantedAuthority(UserProfileAuthority.AUTHORITY)));

        assertThat(factory.from(forged).profileId()).isNull();
    }

    @Test
    void theProfileAuthorityNeedsAProfileAndIsNoRole() {
        assertThat(new UserProfileAuthority(PROFILE).getAuthority()).isEqualTo("TORG_USER_PROFILE");
        assertThat(new UserProfileAuthority(PROFILE).profileId()).isEqualTo(PROFILE);
        assertThatNullPointerException().isThrownBy(() -> new UserProfileAuthority(null));
        assertThatNullPointerException().isThrownBy(() -> new SecurityCallerFactory(null));
    }
}
