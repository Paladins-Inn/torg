/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Common core concept implemented by all 18 catalog entry types (FR-016).
 *
 * <p>Provides uniform identity ({@link #id()} and {@link #slug()}), display name,
 * {@link CatalogArea}, clearance, cosm memberships, and source product codex IDs
 * so generic browse, filter, detail, teaser, and metric components operate without
 * per-category duplication.
 */
public interface CatalogEntry {

    UUID id();

    String name();

    CatalogArea catalogArea();

    /**
     * Returns the base of the entry's reader slug: the persisted stable slug seed when the entry has one, otherwise
     * the normalized name. Canonical slugs resolve collisions on top of this base.
     *
     * @return the normalized slug base
     */
    default String slug() {
        return CatalogSlugs.normalize(CatalogSlugs.seedOrName(slugSeed(), name()));
    }

    /**
     * Returns the persisted stable slug seed. It is pinned to the legacy base on the first rename and reserved
     * collision-free on creation, so reader URLs and slug-backed references survive renames.
     *
     * @return the slug seed, or {@code null} when the slug derives from the current name
     */
    default String slugSeed() {
        return null;
    }

    default Optional<ClearanceLevel> clearance() {
        return Optional.empty();
    }

    default Set<String> cosmSlugs() {
        return Set.of();
    }

    default Set<String> productCodexIds() {
        return Set.of();
    }

    static Set<String> normalizeSlugs(final Collection<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        return raw.stream()
                .filter(Objects::nonNull)
                .map(CatalogSlugs::normalize)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
