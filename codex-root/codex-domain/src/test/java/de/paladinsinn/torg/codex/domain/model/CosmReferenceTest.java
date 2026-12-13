/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the value semantics of {@link CosmReference}.
 */
class CosmReferenceTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void exposesComponentsAndValueEquality() {
        CosmReference reference = new CosmReference(ID, "Aysle");

        assertThat(reference.id()).isEqualTo(ID);
        assertThat(reference.name()).isEqualTo("Aysle");
        assertThat(reference).isEqualTo(new CosmReference(ID, "Aysle"));
    }
}
