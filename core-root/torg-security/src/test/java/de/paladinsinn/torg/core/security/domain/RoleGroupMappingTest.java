/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import de.paladinsinn.torg.core.security.Fixtures;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The role group mapping (ADR-056, ADR-064): exact paths, case-sensitive, no trimming, closed list. Generalises the
 * Codex {@code EditorialRoleGroups} and the DCIS {@code KeycloakGroupAuthoritiesMapper}.
 */
class RoleGroupMappingTest {
    private final RoleGroupMapping mapping = new RoleGroupMapping(Fixtures.catalogue(), " /torg-codex/ ");

    @Test
    void onlyTheExactPathsBelowTheParentGrantRoles() {
        assertThat(mapping.roleOf("/torg-codex/admin")).contains("admin");
        assertThat(mapping.roleOf("/torg-codex/editors/SYN-A")).contains("editors/SYN-A");
        for (String group : Arrays.asList(null, "admin", "/admin", "/torg-codex/Admin", "/torg-codex/admin ",
                " /torg-codex/admin", "/other/admin", "/torg-codex/editors/a/b", "/torg-codex/editors",
                "/torg-codex/chief-editor/x", "/torg-codex/unknown")) {
            assertThat(mapping.roleOf(group)).as(String.valueOf(group)).isEmpty();
        }
    }

    @Test
    void theRolesOfAllGroupsAreCollectedSorted() {
        assertThat(mapping.rolesOf(List.of("/torg-codex/editors/SYN-B", "/x", "/torg-codex/chief-editor")))
                .containsExactly("chief-editor", "editors/SYN-B");
        assertThat(mapping.rolesOf(null)).isEmpty();
    }

    @Test
    void theGroupPathOfARoleIsTheInverse() {
        assertThat(mapping.groupPathOf("editors/SYN-A")).isEqualTo("/torg-codex/editors/SYN-A");
        assertThat(mapping.catalogue()).isNotNull();
        assertThatIllegalArgumentException().isThrownBy(() -> mapping.groupPathOf("nobody"));
    }

    @Test
    void withoutParentTheRoleGroupsAreTopLevel() {
        for (String parent : Arrays.asList(null, "", " / ", "//")) {
            RoleGroupMapping topLevel = new RoleGroupMapping(Fixtures.catalogue(), parent);
            assertThat(topLevel.roleOf("/admin")).contains("admin");
            assertThat(topLevel.groupPathOf("admin")).isEqualTo("/admin");
        }
        assertThatNullPointerException().isThrownBy(() -> new RoleGroupMapping(null, "x"));
    }
}
