/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the default methods of {@link ProductBoundEntry} for implementations that do not override them.
 */
class ProductBoundEntryCoverageTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    /** Minimal product-bound entry relying on every default method. */
    private record MinimalEntry(UUID id, String name, Set<String> products) implements ProductBoundEntry {
        @Override
        public EntityType entityType() {
            return EntityType.SHARD;
        }
    }

    @Test
    void defaultsToNoClearanceAndDerivesCatalogAreaFromEntityType() {
        MinimalEntry entry = new MinimalEntry(ID, "Heart of Coyote", Set.of("core"));

        assertThat(entry.clearanceLevel()).isNull();
        assertThat(entry.clearance()).isEmpty();
        assertThat(entry.catalogArea()).isEqualTo(CatalogArea.SHARD);
        assertThat(entry.slug()).isEqualTo("heart-of-coyote");
    }

    @Test
    void productCodexIdsAreTrimmedAndSkipNullAndBlankValues() {
        Set<String> products = new HashSet<>(Arrays.asList(" core-rulebook ", null, "   ", "aysle"));

        assertThat(new MinimalEntry(ID, "x", products).productCodexIds())
                .containsExactlyInAnyOrder("core-rulebook", "aysle");
    }

    @Test
    void productCodexIdsAreEmptyWithoutProducts() {
        assertThat(new MinimalEntry(ID, "x", null).productCodexIds()).isEmpty();
        assertThat(new MinimalEntry(ID, "x", Set.of()).productCodexIds()).isEmpty();
    }

    @Test
    void recordEntriesExposeTheirProductsAsCodexIds() {
        Spell spell = new Spell(ID, "Spell", ClearanceLevel.BETA, Set.of("core"), null, null, null, null, null, null,
                null, null);

        assertThat(spell.productCodexIds()).containsExactly("core");
        assertThat(spell.clearance()).contains(ClearanceLevel.BETA);
    }
}
