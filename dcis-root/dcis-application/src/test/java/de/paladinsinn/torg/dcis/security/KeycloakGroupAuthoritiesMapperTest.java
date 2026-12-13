/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class KeycloakGroupAuthoritiesMapperTest {
    private final KeycloakGroupAuthoritiesMapper mapper = new KeycloakGroupAuthoritiesMapper();

    @Test
    void mapsOidcGroupsToRoles() {
        OidcIdToken token = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "klenkes74", "groups", List.of("/delphi-council/player", "orga")));

        assertThat(roles(mapper.mapAuthorities(List.of(new OidcUserAuthority(token)))))
                .contains("OIDC_USER", "ROLE_PLAYER", "ROLE_ORGA");
    }

    @Test
    void mapsASingleGroupOfAnOAuth2User() {
        OAuth2UserAuthority authority = new OAuth2UserAuthority(Map.of("sub", "judge", "groups", "Judge"));

        assertThat(roles(mapper.mapAuthorities(List.of(authority)))).contains("ROLE_JUDGE");
    }

    @Test
    void usesTheConfiguredClaim() {
        OAuth2UserAuthority authority = new OAuth2UserAuthority(Map.of("sub", "gm", "roles", List.of("gm")));

        assertThat(roles(new KeycloakGroupAuthoritiesMapper("roles").mapAuthorities(List.of(authority))))
                .contains("ROLE_GM");
    }

    @Test
    void ignoresMissingUnsupportedAndEmptyGroups() {
        OAuth2UserAuthority noGroups = new OAuth2UserAuthority(Map.of("sub", "nobody"));
        OAuth2UserAuthority numericGroups = new OAuth2UserAuthority(Map.of("sub", "numbers", "groups", 42));
        OAuth2UserAuthority blankGroups = new OAuth2UserAuthority(
                Map.of("sub", "blank", "groups", Arrays.asList("/", " ", null)));
        GrantedAuthority plain = new SimpleGrantedAuthority("SCOPE_openid");

        assertThat(roles(mapper.mapAuthorities(List.of(noGroups, numericGroups, blankGroups, plain))))
                .containsExactlyInAnyOrder("OAUTH2_USER", "SCOPE_openid");
    }

    @Test
    void requiresAClaimName() {
        assertThatNullPointerException().isThrownBy(() -> new KeycloakGroupAuthoritiesMapper(null));
    }

    private static List<String> roles(final java.util.Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream().map(GrantedAuthority::getAuthority).distinct().toList();
    }
}
