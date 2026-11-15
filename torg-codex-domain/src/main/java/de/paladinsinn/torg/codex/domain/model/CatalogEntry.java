/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Common core concept implemented by all 17 catalog entry types (FR-016).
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

    default String slug() {
        return CatalogSlugs.normalize(name());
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
