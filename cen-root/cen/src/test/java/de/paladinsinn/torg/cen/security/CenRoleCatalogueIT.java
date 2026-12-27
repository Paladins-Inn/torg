/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The wiring of the role catalogue of CEN in {@code torg-security} (ADR-064, ADR-065): the fixed role {@code editor}
 * and the scoped family {@code editor}, whose closed list of scopes is the configured faction catalogue.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenRoleCatalogueIT {
    @Autowired
    private RoleCatalogue catalogue;

    @Autowired
    private FactionCatalogue factions;

    @Test
    void theFamilyEditorAcceptsTheConfiguredFactionsOnly() {
        assertThat(catalogue.fixedRoles()).containsExactlyInAnyOrder(AdminRole.ROLE, EditorCallerFactory.EDITOR_ROLE);
        assertThat(catalogue.families()).containsExactly(EditorCallerFactory.EDITOR_ROLE);
        assertThat(catalogue.closedScopes(EditorCallerFactory.EDITOR_ROLE)).contains(
                new TreeSet<>(factions.slugs()));
        assertThat(catalogue.authorityOf("editor")).isEqualTo(EditorCallerFactory.ALL_FACTIONS);
        assertThat(catalogue.authorityOf("editor/" + FactionCatalogue.DEFAULT))
                .isEqualTo(EditorCallerFactory.FACTION_PREFIX + FactionCatalogue.DEFAULT);
        assertThat(catalogue.isKnown("editor/unknown-faction")).isFalse();
    }
}
