/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import de.paladinsinn.torg.core.security.Fixtures;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The configurable role policy (ADR-064) with the matrix of the Torg Codex. */
class RolePolicyTest {
    private final RolePolicy policy = Fixtures.policy();

    @Test
    void theAdminChangesEveryRoleAndTheChiefEditorOnlyEditorRoles() {
        Set<String> admin = Set.of(Fixtures.ADMIN);
        Set<String> chief = Set.of(Fixtures.CHIEF);
        assertThat(policy.mayChange(admin, Fixtures.ADMIN)).isTrue();
        assertThat(policy.mayChange(admin, Fixtures.CHIEF)).isTrue();
        assertThat(policy.mayChange(admin, Fixtures.EDITOR_A)).isTrue();
        assertThat(policy.mayChange(chief, Fixtures.EDITOR_A)).isTrue();
        assertThat(policy.mayChange(chief, Fixtures.CHIEF)).isFalse();
        assertThat(policy.mayChange(chief, Fixtures.ADMIN)).isFalse();
        assertThat(policy.mayChange(Set.of(Fixtures.EDITOR_A), Fixtures.EDITOR_B)).isFalse();
        assertThat(policy.mayChange(Arrays.asList(null, Fixtures.ADMIN), Fixtures.EDITOR_B)).isTrue();
        assertThat(policy.mayChange(null, Fixtures.ADMIN)).isFalse();
        assertThat(policy.mayChange(admin, "nobody")).isFalse();
    }

    @Test
    void theFormsShowTheChangeableRolesAndFamilies() {
        assertThat(policy.changeableFixedRoles(Set.of(Fixtures.ADMIN))).containsExactly("admin", "chief-editor");
        assertThat(policy.changeableFixedRoles(Set.of(Fixtures.CHIEF))).isEmpty();
        assertThat(policy.changeableFamilies(Set.of(Fixtures.CHIEF))).containsExactly("editors");
        assertThat(policy.changeableFamilies(Set.of(Fixtures.EDITOR_A))).isEmpty();
        assertThat(policy.changeableFamilies(null)).isEmpty();
    }

    @Test
    void adminProtectedRolesAndTheProfileList() {
        assertThat(policy.adminRole()).isEqualTo("admin");
        assertThat(policy.catalogue()).isNotNull();
        assertThat(policy.isAdmin(Set.of(Fixtures.ADMIN))).isTrue();
        assertThat(policy.isAdmin(Set.of(Fixtures.CHIEF))).isFalse();
        assertThat(policy.isAdmin(null)).isFalse();
        assertThat(policy.isProtectedOwn(Fixtures.ADMIN)).isTrue();
        assertThat(policy.isProtectedOwn(Fixtures.CHIEF)).isFalse();
        assertThat(policy.listsProfiles(Set.of(Fixtures.ADMIN))).isTrue();
        assertThat(policy.listsProfiles(Set.of(Fixtures.CHIEF))).as("switch off").isFalse();
        assertThat(policy.listsProfiles(null)).isFalse();
        RolePolicy lean = Fixtures.policy(Fixtures.CHIEF);
        assertThat(lean.listsProfiles(Arrays.asList(null, Fixtures.CHIEF))).as("switch on").isTrue();
    }

    @Test
    void aPolicyOutsideTheCatalogueStopsTheStart() {
        RoleCatalogue catalogue = Fixtures.catalogue();
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue, Map.of(), List.of(),
                "editors/x", List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue, Map.of(), List.of(), null,
                List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue,
                Map.of("nobody", List.of()), List.of(), "admin", List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue,
                Map.of("admin", List.of("authors/*")), List.of(), "admin", List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue,
                Map.of("admin", Arrays.asList((String) null)), List.of(), "admin", List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue, Map.of(),
                List.of("nobody"), "admin", List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(catalogue, Map.of(), List.of(),
                "admin", List.of("nobody")));
        assertThatNullPointerException().isThrownBy(() -> new RolePolicy(null, Map.of(), List.of(), "admin",
                List.of()));
        RolePolicy minimal = new RolePolicy(catalogue, java.util.Collections.singletonMap("admin", null), null,
                "admin", null);
        assertThat(minimal.mayChange(Set.of("admin"), "admin")).isFalse();
        assertThat(new RolePolicy(catalogue, null, null, "admin", null).isProtectedOwn("admin")).isFalse();
    }
}
