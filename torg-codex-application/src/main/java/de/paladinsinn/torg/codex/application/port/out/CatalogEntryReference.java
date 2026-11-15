/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;

import java.util.Set;
import java.util.UUID;

/**
 * Lightweight projection of a referenced cosm including its product assignment, so reference
 * resolution can hide cosms without products (ADR-019, FR-008/FR-009).
 *
 * @param id       the cosm id
 * @param name     the cosm display name
 * @param products the codex ids of the products the cosm is assigned to
 */
public record CatalogEntryReference(UUID id, String name, Set<String> products) implements ProductBoundEntry {

    @Override
    public EntityType entityType() {
        return EntityType.COSM;
    }
}
