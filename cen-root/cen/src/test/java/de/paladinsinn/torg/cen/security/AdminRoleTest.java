/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.security.security.RoleGroupAuthorities;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The role of the administrators (ADR-056, ADR-064, ADR-065): only the exact group {@code /cen/admin} grants it, it is
 * no editor role and no editor role is it, and an inactive profile holds it no longer.
 */
class AdminRoleTest {
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of("delphi-council"));
    private static final RoleCatalogue CATALOGUE = new RoleCatalogue(
            List.of(AdminRole.ROLE, EditorCallerFactory.EDITOR_ROLE),
            Map.of(EditorCallerFactory.EDITOR_ROLE, EditorCallerFactory.FACTION_PREFIX),
            Map.of(EditorCallerFactory.EDITOR_ROLE, FACTIONS.slugs()));
    private static final RoleGroupAuthorities GROUPS =
            new RoleGroupAuthorities(new RoleGroupMapping(CATALOGUE, "cen"), "groups");

    private static Set<String> authorities(final String... groups) {
        List<GrantedAuthority> login = List.of(new OAuth2UserAuthority(Map.of("sub", "syn", "groups",
                List.of(groups))));
        return GROUPS.authoritiesOf(GROUPS.rolesOfUsers(login)).stream().map(GrantedAuthority::getAuthority)
                .collect(java.util.stream.Collectors.toSet());
    }

    private static TestingAuthenticationToken user(final GrantedAuthority... authorities) {
        return new TestingAuthenticationToken("syn", null, List.of(authorities));
    }

    @Test
    void onlyTheExactGroupGrantsTheRole() {
        assertThat(authorities("/cen/admin")).containsExactly(AdminRole.AUTHORITY);
        assertThat(authorities("/CEN/admin", "/cen/Admin", "/cen/admin/", " /cen/admin", "/cen/admin/deeper",
                "/dcis/admin", "/admin", "admin")).isEmpty();
        assertThat(authorities("/cen/editor")).containsExactly(EditorCallerFactory.ALL_FACTIONS);
    }

    @Test
    void anAdministratorIsNoEditorAndAnEditorIsNoAdministrator() {
        TestingAuthenticationToken admin = user(new SimpleGrantedAuthority(AdminRole.AUTHORITY));
        TestingAuthenticationToken editor = user(new SimpleGrantedAuthority(EditorCallerFactory.ALL_FACTIONS));

        assertThat(AdminRole.isHeldBy(admin)).isTrue();
        assertThat(new EditorCallerFactory(FACTIONS).from(admin).isEditor()).isFalse();
        assertThat(AdminRole.isHeldBy(editor)).isFalse();
    }

    @Test
    void anInactiveProfileOrAMissingLoginHoldsNoRole() {
        GrantedAuthority role = new SimpleGrantedAuthority(AdminRole.AUTHORITY);
        TestingAuthenticationToken unauthenticated = user(role);
        unauthenticated.setAuthenticated(false);

        assertThat(AdminRole.isHeldBy(user(role, new UserProfileAuthority(UUID.randomUUID(), true)))).isTrue();
        assertThat(AdminRole.isHeldBy(user(role, new UserProfileAuthority(UUID.randomUUID(), false)))).isFalse();
        assertThat(AdminRole.isHeldBy(unauthenticated)).isFalse();
        assertThat(AdminRole.isHeldBy(null)).isFalse();
    }
}
