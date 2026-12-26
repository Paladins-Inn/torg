/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The closed list of the role groups and the authorities of their roles (ADR-056, ADR-064), adapted from the DCIS test
 * {@code KeycloakGroupAuthoritiesMapperTest}. All groups are synthetic.
 */
class RoleGroupAuthoritiesTest {
    private final RoleGroupAuthorities groups =
            new RoleGroupAuthorities(new RoleGroupMapping(Fixtures.catalogue(), "syn-codex"), "groups");

    @Test
    void theGroupClaimMayBeAListOrASingleGroup() {
        assertThat(groups.rolesOf(Map.of("groups", Arrays.asList("/syn-codex/admin", null, "/syn-codex/Admin"))))
                .containsExactly(Fixtures.ADMIN);
        assertThat(groups.rolesOf(Map.of("groups", "/syn-codex/editors/SYN-A"))).containsExactly(Fixtures.EDITOR_A);
        assertThat(groups.rolesOf(Map.of("groups", 42))).isEmpty();
        assertThat(groups.rolesOf(Map.of())).isEmpty();
        assertThat(groups.rolesOf((Map<String, Object>) null)).isEmpty();
    }

    @Test
    void onlyOAuth2UsersCarryGroups() {
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("SCOPE_openid"),
                new OAuth2UserAuthority(Map.of("sub", "syn", "groups", List.of("/syn-codex/chief-editor"))));

        assertThat(groups.rolesOfUsers(authorities)).containsExactly(Fixtures.CHIEF);
    }

    @Test
    void theAuthoritiesAreThoseOfTheCatalogueAndUnknownRolesAreDropped() {
        assertThat(groups.authoritiesOf(List.of(Fixtures.CHIEF, Fixtures.EDITOR_B, "handler")))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_CHIEF_EDITOR", "ROLE_EDITOR_SYN-B");
        assertThat(groups.catalogue().fixedRoles()).contains(Fixtures.ADMIN);
    }
}
