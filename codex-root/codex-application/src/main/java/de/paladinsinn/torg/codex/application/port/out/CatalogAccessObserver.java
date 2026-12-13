/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.UUID;

/**
 * Driven port reporting catalog entries hidden because they have no product assignment
 * (ADR-019, FR-016/FR-017).
 *
 * <p>Called once per encounter, without deduplication across requests. Implementations must
 * not record caller identity, authorities, owned products or credentials.
 */
public interface CatalogAccessObserver {

    /**
     * Reports an entry without product assignment.
     *
     * @param area the catalog area of the entry
     * @param id   the entry id
     * @param name the entry display name
     */
    void entryWithoutProducts(EntityType area, UUID id, String name);
}
