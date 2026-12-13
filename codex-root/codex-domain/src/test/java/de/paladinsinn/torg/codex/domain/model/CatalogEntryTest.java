/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the default methods and slug normalization helper of {@link CatalogEntry}.
 */
class CatalogEntryTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    /** Minimal catalog entry relying on every default method. */
    private record MinimalEntry(UUID id, String name) implements CatalogEntry {
        @Override
        public CatalogArea catalogArea() {
            return CatalogArea.ARTICLE;
        }
    }

    @Test
    void defaultsToNoClearanceCosmsOrProducts() {
        MinimalEntry entry = new MinimalEntry(ID, "Rules Update");

        assertThat(entry.slugSeed()).isNull();
        assertThat(entry.slug()).isEqualTo("rules-update");
        assertThat(entry.clearance()).isEmpty();
        assertThat(entry.cosmSlugs()).isEmpty();
        assertThat(entry.productCodexIds()).isEmpty();
    }

    @Test
    void normalizeSlugsSkipsNullAndUnsluggableValues() {
        assertThat(CatalogEntry.normalizeSlugs(Arrays.asList("Core Earth", null, "!!!", "core-earth", "Aysle")))
                .containsExactlyInAnyOrder("core-earth", "aysle");
    }

    @Test
    void normalizeSlugsOfNothingIsEmpty() {
        assertThat(CatalogEntry.normalizeSlugs(null)).isEmpty();
        assertThat(CatalogEntry.normalizeSlugs(List.of())).isEmpty();
    }
}
