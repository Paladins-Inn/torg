/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the registry used without an identity provider: nothing is ever mapped (ADR-025). */
class EditorialPublicationRegistryTest {

    @Test
    void noneRegistersNothingSoScopedAccessStaysDenied() {
        assertThat(EditorialPublicationRegistry.NONE.register(UUID.randomUUID(), "core-rulebook")).isFalse();
        assertThat(EditorialPublicationRegistry.NONE.reconcile()).isZero();
    }
}
