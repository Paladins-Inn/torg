/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the value semantics of {@link PublicationReference}.
 */
class PublicationReferenceTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void exposesComponentsAndValueEquality() {
        PublicationReference reference = new PublicationReference(ID, "Core Rules");

        assertThat(reference.id()).isEqualTo(ID);
        assertThat(reference.name()).isEqualTo("Core Rules");
        assertThat(reference).isEqualTo(new PublicationReference(ID, "Core Rules"));
    }
}
