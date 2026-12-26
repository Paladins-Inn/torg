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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/** The closed role catalogue (ADR-064): fixed and scoped roles, their authorities, and the exact comparison. */
class RoleCatalogueTest {
    private final RoleCatalogue catalogue = Fixtures.catalogue();

    @Test
    void fixedAndScopedRolesAreKnownAndMapToTheirAuthorities() {
        assertThat(catalogue.fixedRoles()).containsExactly("admin", "chief-editor");
        assertThat(catalogue.families()).containsExactly("editors");
        assertThat(catalogue.isKnown("admin")).isTrue();
        assertThat(catalogue.isKnown("editors/SYN-A")).isTrue();
        assertThat(catalogue.authorityOf("chief-editor")).isEqualTo("ROLE_CHIEF_EDITOR");
        assertThat(catalogue.authorityOf("editors/SYN-a")).isEqualTo("ROLE_EDITOR_SYN-a");
        assertThat(catalogue.scopedRole("editors", "SYN-A")).isEqualTo("editors/SYN-A");
        assertThat(catalogue.familyOf("editors/SYN-A")).contains("editors");
    }

    @Test
    void otherSpellingsAndMalformedScopesAreUnknown() {
        for (String role : Arrays.asList(null, "Admin", " admin", "admin ", "editors", "editors/", "editors/a/b",
                "editors/a b", "editors/a\u0001", "authors/a", "x".repeat(256), "editors/" + "x".repeat(250))) {
            assertThat(catalogue.isKnown(role)).as(String.valueOf(role)).isFalse();
        }
        assertThat(catalogue.familyOf(null)).isEmpty();
        assertThat(catalogue.familyOf("admin")).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> catalogue.authorityOf("unknown"));
        assertThatIllegalArgumentException().isThrownBy(() -> catalogue.scopedRole("authors", "a"));
        assertThatIllegalArgumentException().isThrownBy(() -> catalogue.scopedRole("editors", "a/b"));
    }

    @Test
    void authoritiesMapBackToTheirRoles() {
        assertThat(catalogue.roleOfAuthority("ROLE_ADMIN")).contains("admin");
        assertThat(catalogue.roleOfAuthority("ROLE_CHIEF_EDITOR")).contains("chief-editor");
        assertThat(catalogue.roleOfAuthority("ROLE_EDITOR_SYN-A")).contains("editors/SYN-A");
        assertThat(catalogue.roleOfAuthority("ROLE_EDITOR_")).isEmpty();
        assertThat(catalogue.roleOfAuthority("ROLE_OTHER")).isEmpty();
        assertThat(catalogue.roleOfAuthority(null)).isEmpty();
    }

    @Test
    void knownOfDropsUnknownAndNullRoles() {
        assertThat(catalogue.knownOf(Arrays.asList("editors/SYN-B", null, "nobody", "admin")))
                .containsExactly("admin", "editors/SYN-B");
        assertThat(catalogue.knownOf(null)).isEmpty();
    }

    @Test
    void aMalformedCatalogueStopsTheStart() {
        assertThatIllegalArgumentException().isThrownBy(() -> new RoleCatalogue(List.of("Admin"), Map.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RoleCatalogue(Arrays.asList((String) null),
                Map.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RoleCatalogue(List.of("a"), Map.of("a", "ROLE_A")));
        assertThatIllegalArgumentException().isThrownBy(() -> new RoleCatalogue(List.of(), Map.of("a", "EDITOR_")));
        assertThatIllegalArgumentException().isThrownBy(() -> new RoleCatalogue(List.of(),
                java.util.Collections.singletonMap("a", null)));
        RoleCatalogue empty = new RoleCatalogue(null, null);
        assertThat(empty.fixedRoles()).isEmpty();
        assertThat(empty.families()).isEmpty();
    }
}
