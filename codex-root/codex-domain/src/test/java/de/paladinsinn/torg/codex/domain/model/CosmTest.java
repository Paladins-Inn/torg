/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the cosm slug derivation of {@link Cosm}.
 */
class CosmTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void cosmIsItsOwnNormalizedCosmSlug() {
        assertThat(cosm("Core Earth").cosmSlugs()).containsExactly("core-earth");
    }

    @Test
    void cosmWithoutSlugHasNoCosmSlug() {
        assertThat(cosm(null).cosmSlugs()).isEmpty();
    }

    private static Cosm cosm(final String slug) {
        return new Cosm(ID, slug, "Core Earth", null, Set.of("core"), Map.of(), null, null);
    }
}
