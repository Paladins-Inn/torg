/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A catalog entry whose access is bound to the products (codex ids) it is assigned to (ADR-019).
 *
 * <p>Implemented by the records of the 14 product-bound catalog areas. Reference data (publications and
 * tags) implements {@link CatalogEntry} directly and is not product-bound.
 */
public interface ProductBoundEntry extends CatalogEntry {

    /**
     * Returns the stable identifier of the entry.
     *
     * @return the entry id
     */
    @Override
    UUID id();

    /**
     * Returns the display name of the entry.
     *
     * @return the entry name
     */
    @Override
    String name();

    /**
     * Returns the clearance level of the entry, if any.
     *
     * @return the clearance level, or {@code null}
     */
    default ClearanceLevel clearanceLevel() {
        return null;
    }

    /**
     * Returns the codex ids of the products the entry is assigned to.
     *
     * @return the assigned products; {@code null} or empty means the entry is unassigned
     */
    Set<String> products();

    /**
     * Returns the catalog area of the entry.
     *
     * @return the catalog area
     */
    EntityType entityType();

    @Override
    default CatalogArea catalogArea() {
        return CatalogArea.fromEntityType(entityType());
    }

    @Override
    default Optional<ClearanceLevel> clearance() {
        return Optional.ofNullable(clearanceLevel());
    }

    @Override
    default Set<String> productCodexIds() {
        if (products() == null || products().isEmpty()) {
            return Set.of();
        }
        return products().stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
