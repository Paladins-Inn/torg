/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The closed list of the group mapping (ADR-056): a group named like a role of a user profile counts only at its exact
 * path, so a group {@code admin} below another group grants nothing, and every other group grants nothing either.
 */
class KeycloakRoleGroupsTest {
    private static List<String> roles(final KeycloakGroupAuthoritiesMapper mapper, final Object groups) {
        Collection<? extends GrantedAuthority> result = mapper.mapAuthorities(
                List.of(new OAuth2UserAuthority(Map.of("sub", "syn", "groups", groups))));
        return result.stream().map(GrantedAuthority::getAuthority).filter(a -> a.startsWith("ROLE_")).sorted()
                .toList();
    }

    @Test
    void topLevelRoleGroupsCountAndNestedOnesAreIgnored() {
        KeycloakGroupAuthoritiesMapper strict = new KeycloakGroupAuthoritiesMapper("groups", null);

        assertThat(roles(strict, List.of("/admin", "/orga", "/team/judge", "/x/y/commander", "/team/player")))
                .containsExactly("ROLE_ADMIN", "ROLE_ORGA");
        assertThat(roles(strict, List.of("orga", "admin", " judge ", "player")))
                .as("a name without path never grants a role, and no other group grants one")
                .isEmpty();
    }

    @Test
    void aConfiguredParentIsTheOnlyPlaceOfTheRoleGroups() {
        KeycloakGroupAuthoritiesMapper strict = new KeycloakGroupAuthoritiesMapper("groups", "/delphi-council/");

        // The path is compared exactly (case-sensitive, ADR-056): "/Delphi-Council/Orga" is another group.
        assertThat(roles(strict, List.of("/delphi-council/admin", "/admin", "/other/judge", "/Delphi-Council/Orga",
                "/delphi-council/orga", "delphi-council/judge")))
                .containsExactly("ROLE_ADMIN", "ROLE_ORGA");
    }

    @Test
    void groupsOutsideTheClosedListGrantNothing() {
        List<String> others = List.of("/some-team/admin", "/other", "admin", "/dcis/unknown", "/dcis/player", "/x",
                "/dcis/admin/extra", "/dcis");

        assertThat(roles(new KeycloakGroupAuthoritiesMapper(), others)).isEmpty();
        assertThat(roles(new KeycloakGroupAuthoritiesMapper("groups", "dcis"), others)).isEmpty();
        assertThat(roles(new KeycloakGroupAuthoritiesMapper("groups", "dcis"), "/dcis/unknown")).isEmpty();
    }

    @Test
    void thePathOfARoleGroupFollowsTheParent() {
        assertThat(KeycloakGroupAuthoritiesMapper.rolePath(null, UserRole.ADMIN)).isEqualTo("/admin");
        assertThat(KeycloakGroupAuthoritiesMapper.rolePath(" ", UserRole.HANDLER)).isEqualTo("/handler");
        assertThat(KeycloakGroupAuthoritiesMapper.rolePath("/dcis/", UserRole.JUDGE)).isEqualTo("/dcis/judge");
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("", "/commander")).contains(UserRole.COMMANDER);
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("", " /commander ")).isEmpty();
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("", "/Commander")).isEmpty();
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("dcis", "/DCIS/commander")).isEmpty();
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("", "commander")).isEmpty();
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("", "/team/commander")).isEmpty();
        assertThat(KeycloakGroupAuthoritiesMapper.roleOf("", "/player")).isEmpty();
    }

    @Test
    void theParentLosesOnlyItsOuterSlashes() {
        assertThat(KeycloakGroupAuthoritiesMapper.rolePath("///", UserRole.ADMIN)).isEqualTo("/admin");
        assertThat(KeycloakGroupAuthoritiesMapper.rolePath("dcis", UserRole.ADMIN)).isEqualTo("/dcis/admin");
        assertThat(KeycloakGroupAuthoritiesMapper.rolePath(" //dcis/team// ", UserRole.ADMIN))
                .isEqualTo("/dcis/team/admin");
    }
}
