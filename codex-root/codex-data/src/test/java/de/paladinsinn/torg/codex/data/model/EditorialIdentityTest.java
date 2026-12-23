/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the constructor and accessors of {@link EditorialIdentity}. */
class EditorialIdentityTest {

    @Test
    void constructorSetsTheDisplayNameAndLeavesTheRestOpen() {
        final EditorialIdentity identity = new EditorialIdentity("https://issuer.example", "subject-1", "Editor One");

        assertThat(identity.getDisplayName()).isEqualTo("Editor One");
        assertThat(identity.getId()).isNull();
        assertThat(identity.getClosedAt()).isNull();
    }

    @Test
    void displayNameCanBeChanged() {
        final EditorialIdentity identity = new EditorialIdentity("issuer", "subject", "Old");

        identity.setDisplayName("New");

        assertThat(identity.getDisplayName()).isEqualTo("New");
    }
}
