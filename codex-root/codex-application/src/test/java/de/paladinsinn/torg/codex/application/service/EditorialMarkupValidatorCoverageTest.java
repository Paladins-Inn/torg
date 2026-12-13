/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The editor-in-chief shortcut of the markup validator and the position of several unresolved references.
 */
class EditorialMarkupValidatorCoverageTest {

    private final EditorialMarkupValidator validator = new EditorialMarkupValidator(new EditorialReferenceLookup() {
        @Override
        public Set<String> knownPublications(final Set<String> codexIds) {
            return codexIds.contains("fixture-a") ? Set.of("fixture-a") : Set.of();
        }

        @Override
        public Set<String> resolvableReferences(final EntityType type, final Set<String> identifiers) {
            return Set.of();
        }

        @Override
        public Set<UUID> existing(final CatalogArea area, final Set<UUID> ids) {
            return Set.of();
        }
    });

    @Test
    void theChiefShortcutAcceptsAnyKnownPublicationButStillReportsUnknownOnes() {
        assertThat(validator.validate(Map.of(), Map.of("text", "<IF:fixture-a>x</IF>"))).isEmpty();

        assertThat(validator.validate(Map.of(), Map.of("text", "<IF:fixture-a>x</IF><IF:fixture-z>y</IF>")))
                .singleElement().satisfies(issue -> {
                    assertThat(issue.code()).isEqualTo("unknown-publication");
                    assertThat(issue.message()).contains("line 1, column 21").doesNotContain("fixture-z");
                });
    }

    @Test
    void severalUnresolvedReferencesAreReportedOnceAtTheEarliestOne() {
        var issues = validator.validate(Map.of(), Map.of("text", "Intro\n<spell:zeta> and <spell:alpha> or <perk:beta>"));

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.code()).isEqualTo("unresolved-reference");
            assertThat(issue.message()).contains("line 2, column 1").doesNotContain("zeta").doesNotContain("alpha");
        });
    }
}
