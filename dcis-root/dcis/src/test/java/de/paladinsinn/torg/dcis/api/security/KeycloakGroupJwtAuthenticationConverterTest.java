/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KeycloakGroupJwtAuthenticationConverterTest {
    private final KeycloakGroupJwtAuthenticationConverter converter =
            new KeycloakGroupJwtAuthenticationConverter("groups");

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("token").header("alg", "none").subject("subject-id");
    }

    @Test
    void groupsBecomeRolesAndThePreferredUsernameTheName() {
        AbstractAuthenticationToken token = converter.convert(jwt()
                .claim("preferred_username", "klenkes74")
                .claim("groups", List.of("/dcis/orga", "player"))
                .build());

        assertThat(token.getName()).isEqualTo("klenkes74");
        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ORGA", "ROLE_PLAYER");
    }

    @Test
    void theSubjectIsTheFallbackNameAndNoGroupsMeansNoRoles() {
        assertThat(converter.convert(jwt().build()).getName()).isEqualTo("subject-id");
        assertThat(converter.convert(jwt().claim("preferred_username", " ").build()).getName())
                .isEqualTo("subject-id");
        assertThat(converter.convert(jwt().build()).getAuthorities()).isEmpty();
    }

    @Test
    void theGroupClaimIsConfigurable() {
        AbstractAuthenticationToken token = new KeycloakGroupJwtAuthenticationConverter("dcis-groups")
                .convert(jwt().claim("dcis-groups", "admin").claim("groups", List.of("player")).build());

        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void theGroupClaimIsRequired() {
        assertThatThrownBy(() -> new KeycloakGroupJwtAuthenticationConverter(null))
                .isInstanceOf(NullPointerException.class);
    }
}
