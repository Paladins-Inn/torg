/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    @Test
    void withoutStoredNamesNoFactionHasOne() {
        assertThat(catalog.factionNames()).isEmpty();
    }

    @Test
    void withoutCodexIdsNoCosmHasOne() {
        assertThat(catalog.cosmIds()).isEmpty();
        assertThat(catalog.cosmId("core-earth")).isEmpty();
        assertThat(catalog.cosmId(null)).isEmpty();
    }

    @Test
    void knowsTheCodexIdOfTheCosmsThatHaveOne() {
        UUID id = UUID.fromString("f56ffdc1-8637-4ebb-835f-4a39e24f21da");
        CatalogReferencePort withIds = new CatalogReferencePort() {
            @Override
            public List<String> factions() {
                return List.of();
            }

            @Override
            public List<String> cosms() {
                return List.of("core-earth", "universal");
            }

            @Override
            public Map<String, UUID> cosmIds() {
                return Map.of("core-earth", id);
            }
        };

        assertThat(withIds.cosmId("core-earth")).contains(id);
        assertThat(withIds.cosmId("universal")).isEmpty();
        assertThat(withIds.cosmId(null)).isEmpty();
    }

    @Test
    void everyKnownFactionCanBeChosenUnlessThePortSaysOtherwise() {
        CatalogReferencePort withWithdrawn = new CatalogReferencePort() {
            @Override
            public List<String> factions() {
                return List.of("delphi-council", "syn-withdrawn");
            }

            @Override
            public List<String> withdrawnFactions() {
                return List.of("syn-withdrawn");
            }

            @Override
            public List<String> cosms() {
                return List.of();
            }
        };

        assertThat(catalog.withdrawnFactions()).isEmpty();
        assertThat(catalog.isWithdrawnFaction("delphi-council")).isFalse();
        assertThat(catalog.cosmNames()).isEmpty();
        assertThat(withWithdrawn.isWithdrawnFaction("syn-withdrawn")).isTrue();
        assertThat(withWithdrawn.isWithdrawnFaction("delphi-council")).isFalse();
        assertThat(withWithdrawn.isWithdrawnFaction("nobody")).isFalse();
    }
}
