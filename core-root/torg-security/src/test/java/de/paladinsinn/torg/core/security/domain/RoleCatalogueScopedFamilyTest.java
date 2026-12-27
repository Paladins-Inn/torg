/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * A fixed role and a scoped family of the same name, and the closed lists of scopes (ADR-064): {@code editor} grants
 * {@code ROLE_EDITOR}, {@code editor/<scope>} grants {@code ROLE_EDITOR_<scope>} only for the listed scopes, and the
 * group paths are compared exactly (ADR-056). The scopes are synthetic.
 */
class RoleCatalogueScopedFamilyTest {
    private static final RoleCatalogue CATALOGUE = new RoleCatalogue(List.of("editor", "admin"),
            Map.of("editor", "ROLE_EDITOR_", "authors", "ROLE_AUTHOR_"),
            Map.of("editor", List.of("syn-faction", "delphi-council")));

    @Test
    void theFixedRoleAndTheFamilyOfTheSameNameMapToTheirAuthorities() {
        assertThat(CATALOGUE.fixedRoles()).containsExactly("admin", "editor");
        assertThat(CATALOGUE.families()).containsExactly("authors", "editor");
        assertThat(CATALOGUE.authorityOf("editor")).isEqualTo("ROLE_EDITOR");
        assertThat(CATALOGUE.authorityOf("editor/syn-faction")).isEqualTo("ROLE_EDITOR_syn-faction");
        assertThat(CATALOGUE.familyOf("editor")).isEmpty();
        assertThat(CATALOGUE.familyOf("editor/delphi-council")).contains("editor");
        assertThat(CATALOGUE.scopedRole("editor", "syn-faction")).isEqualTo("editor/syn-faction");
        assertThat(CATALOGUE.roleOfAuthority("ROLE_EDITOR")).contains("editor");
        assertThat(CATALOGUE.roleOfAuthority("ROLE_EDITOR_syn-faction")).contains("editor/syn-faction");
    }

    @Test
    void aClosedFamilyAcceptsOnlyTheListedScopesExactly() {
        for (String role : Arrays.asList("editor/unknown", "editor/Syn-faction", "editor/syn-faction ",
                "editor/ syn-faction", "editor/syn-faction/deeper", "editor/", "Editor/syn-faction")) {
            assertThat(CATALOGUE.isKnown(role)).as(role).isFalse();
        }
        assertThat(CATALOGUE.roleOfAuthority("ROLE_EDITOR_unknown")).isEmpty();
        assertThat(CATALOGUE.knownOf(List.of("editor", "editor/unknown", "editor/syn-faction")))
                .containsExactly("editor", "editor/syn-faction");
        assertThatIllegalArgumentException().isThrownBy(() -> CATALOGUE.scopedRole("editor", "unknown"));
        assertThatIllegalArgumentException().isThrownBy(() -> CATALOGUE.authorityOf("editor/unknown"));
    }

    @Test
    void anOpenFamilyStaysOpenAndOnlyClosedFamiliesListTheirScopes() {
        assertThat(CATALOGUE.isKnown("authors/anything")).isTrue();
        assertThat(CATALOGUE.closedScopes("editor")).contains(Set.of("delphi-council", "syn-faction"));
        assertThat(CATALOGUE.closedScopes("editor").orElseThrow()).containsExactly("delphi-council", "syn-faction");
        assertThat(CATALOGUE.closedScopes("authors")).isEmpty();
        assertThat(CATALOGUE.closedScopes("unknown")).isEmpty();
        assertThat(new RoleCatalogue(List.of("a"), Map.of(), null).closedScopes("a")).isEmpty();

        RoleCatalogue empty = new RoleCatalogue(List.of(), Map.of("editor", "ROLE_EDITOR_"),
                Collections.singletonMap("editor", null));
        assertThat(empty.closedScopes("editor")).contains(Set.of());
        assertThat(empty.isKnown("editor/syn-faction")).isFalse();
    }

    @Test
    void aMalformedCatalogueStopsTheStart() {
        assertThatIllegalArgumentException().as("same name, other prefix")
                .isThrownBy(() -> new RoleCatalogue(List.of("editor"), Map.of("editor", "ROLE_EDITOR")));
        assertThatIllegalArgumentException().as("same name, other prefix")
                .isThrownBy(() -> new RoleCatalogue(List.of("editor"), Map.of("editor", "ROLE_AUTHOR_")));
        assertThatIllegalArgumentException().as("list of an unknown family")
                .isThrownBy(() -> new RoleCatalogue(List.of("editor"), Map.of(), Map.of("editor", List.of("a"))));
        for (String scope : Arrays.asList(null, "", "a/b", "a b", "x".repeat(250))) {
            assertThatIllegalArgumentException().as(String.valueOf(scope))
                    .isThrownBy(() -> new RoleCatalogue(List.of(), Map.of("editor", "ROLE_EDITOR_"),
                            Map.of("editor", Arrays.asList("a", scope))));
        }
        assertThat(new RoleCatalogue(List.of(), Map.of("editor", "ROLE_EDITOR_"),
                Map.of("editor", List.of("x".repeat(248)))).isKnown("editor/" + "x".repeat(248))).isTrue();
    }

    @Test
    void theGroupPathsOfTheFixedRoleAndTheFamilyAreComparedExactly() {
        RoleGroupMapping mapping = new RoleGroupMapping(CATALOGUE, "/syn/");

        assertThat(mapping.rolesOf(Arrays.asList("/syn/editor", "/syn/editor/syn-faction", "/syn/editor/unknown",
                "/syn/editor/syn-faction/deeper", "/SYN/editor/delphi-council", " /syn/editor/delphi-council",
                "/syn/editor/delphi-council ", "/other/editor/delphi-council", "editor", null)))
                .containsExactly("editor", "editor/syn-faction");
        assertThat(mapping.groupPathOf("editor")).isEqualTo("/syn/editor");
        assertThat(mapping.groupPathOf("editor/delphi-council")).isEqualTo("/syn/editor/delphi-council");
    }

    @Test
    void theRolePolicyKeepsTheFixedRoleAndTheFamilyApart() {
        RolePolicy policy = new RolePolicy(CATALOGUE, Map.of("admin", List.of("editor/*"), "editor", List.of("editor")),
                List.of(), "admin", List.of());

        assertThat(policy.mayChange(List.of("admin"), "editor/syn-faction")).isTrue();
        assertThat(policy.mayChange(List.of("admin"), "editor/unknown")).isFalse();
        assertThat(policy.mayChange(List.of("admin"), "editor")).isFalse();
        assertThat(policy.mayChange(List.of("editor"), "editor")).isTrue();
        assertThat(policy.mayChange(List.of("editor"), "editor/syn-faction")).isFalse();
        assertThat(policy.changeableFamilies(List.of("admin"))).containsExactly("editor");
        assertThat(policy.changeableFixedRoles(List.of("admin"))).isEmpty();
    }
}
