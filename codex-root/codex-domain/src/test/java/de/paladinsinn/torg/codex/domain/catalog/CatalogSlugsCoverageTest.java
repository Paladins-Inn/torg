/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers seed selection, seed reservation and multi-level collision handling of {@link CatalogSlugs}.
 */
class CatalogSlugsCoverageTest {

    private static final UUID ID = UUID.fromString("ABCDEF12-0000-0000-0000-000000000001");

    @Test
    void prefersThePersistedSeedOverTheName() {
        assertThat(CatalogSlugs.seedOrName("stable-seed", "Renamed")).isEqualTo("stable-seed");
        assertThat(CatalogSlugs.seedOrName(null, "Renamed")).isEqualTo("Renamed");
    }

    @Test
    void reserveSeedRequiresIdAndClaimedSet() {
        assertThatThrownBy(() -> CatalogSlugs.reserveSeed("Name", null, Set.of()))
                .isInstanceOf(NullPointerException.class).hasMessage("id must not be null");
        assertThatThrownBy(() -> CatalogSlugs.reserveSeed("Name", ID, null))
                .isInstanceOf(NullPointerException.class).hasMessage("claimed must not be null");
    }

    @Test
    void reserveSeedUsesNameThenShortHexThenFullUuid() {
        assertThat(CatalogSlugs.reserveSeed("Fire Ball", ID, Set.of("other"))).isEqualTo("fire-ball");
        assertThat(CatalogSlugs.reserveSeed("Fire Ball", ID, Set.of("fire-ball"))).isEqualTo("fire-ball-abcdef12");
        assertThat(CatalogSlugs.reserveSeed("Fire Ball", ID, Set.of("fire-ball", "fire-ball-abcdef12")))
                .isEqualTo("fire-ball-abcdef12-0000-0000-0000-000000000001");
    }

    @Test
    void reserveSeedFallsBackToShortHexForNamesWithoutAlphanumerics() {
        assertThat(CatalogSlugs.reserveSeed("!!!", ID, Set.of())).isEqualTo("abcdef12");
        assertThat(CatalogSlugs.reserveSeed(null, ID, Set.of("abcdef12"))).isEqualTo("abcdef12-abcdef12");
    }

    @Test
    void canonicalSlugsEscalateToFullUuidOnSecondCollisionAndUseShortHexForEmptyBases() {
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID third = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID unnamed = UUID.fromString("ffffffff-0000-0000-0000-000000000004");
        Map<UUID, String> names = Map.of(first, "Foo", second, "Foo", third, "Foo", unnamed, "???");

        Map<UUID, String> slugs = CatalogSlugs.resolveCanonicalSlugs(
                List.of(third, unnamed, second, first), Function.identity(), names::get);

        assertThat(slugs).containsOnly(
                Map.entry(first, "foo"),
                Map.entry(second, "foo-00000000"),
                Map.entry(third, "foo-00000000-0000-0000-0000-000000000003"),
                Map.entry(unnamed, "ffffffff"));
    }
}
