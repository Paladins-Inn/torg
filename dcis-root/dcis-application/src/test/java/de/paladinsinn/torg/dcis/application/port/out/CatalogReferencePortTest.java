/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogReferencePortTest {
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("delphi-council");
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth");
        }
    };

    @Test
    void knowsConfiguredSlugsOnly() {
        assertThat(catalog.isKnownFaction("delphi-council")).isTrue();
        assertThat(catalog.isKnownFaction("other")).isFalse();
        assertThat(catalog.isKnownFaction(null)).isFalse();
        assertThat(catalog.isKnownCosm("core-earth")).isTrue();
        assertThat(catalog.isKnownCosm("aysle")).isFalse();
        assertThat(catalog.isKnownCosm(null)).isFalse();
    }
}
