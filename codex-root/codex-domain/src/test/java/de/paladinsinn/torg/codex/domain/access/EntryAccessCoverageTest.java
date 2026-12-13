/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Spell;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers the {@code null} required-products guard of {@link EntryAccess.Teaser}.
 */
class EntryAccessCoverageTest {

    private static final UUID ID = UUID.fromString("6f1c2d3e-0000-4000-8000-000000000001");

    @Test
    void teaserRejectsNullRequiredProducts() {
        assertThatThrownBy(() -> new EntryAccess.Teaser<Spell>(ID, "Spell", EntityType.SPELL, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A teaser requires at least one granting product");
    }
}
