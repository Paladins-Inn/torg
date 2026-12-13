/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies slug and product identifier derivation of {@link Publication}.
 */
class PublicationTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void codexIdIsTheTrimmedProductIdentifier() {
        assertThat(publication(" core-rulebook ").productCodexIds()).containsExactly("core-rulebook");
        assertThat(publication(null).productCodexIds()).isEmpty();
        assertThat(publication("  ").productCodexIds()).isEmpty();
    }

    @Test
    void slugFallsBackToTheNameWhenTheCodexIdHasNoSlug() {
        assertThat(publication("Core-Rulebook").slug()).isEqualTo("core-rulebook");
        assertThat(publication("!!!").slug()).isEqualTo("torg-eternity-core-rules");
    }

    @Test
    void publicationsHaveNoClearance() {
        assertThat(publication("x").clearance()).isEmpty();
    }

    private static Publication publication(final String codexId) {
        return new Publication(ID, codexId, "Torg Eternity Core Rules", 0, null, Set.of());
    }
}
