/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.Set;
import java.util.UUID;

/**
 * A catalog entry whose access is bound to the products (codex ids) it is assigned to (ADR-019).
 *
 * <p>Implemented by the records of the 14 product-bound catalog areas. Reference data (articles,
 * publications and tags) is not product-bound.
 */
public interface ProductBoundEntry {

    /**
     * Returns the stable identifier of the entry.
     *
     * @return the entry id
     */
    UUID id();

    /**
     * Returns the display name of the entry.
     *
     * @return the entry name
     */
    String name();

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
}
