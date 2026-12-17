/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.markup.EntityType;

import jakarta.validation.constraints.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Framework-independent domain model for a cosm (reality / alternate dimension).
 */
public record Cosm(
    @NotNull UUID id,
    @NotNull String slug,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    Set<String> products,
    Map<String, Integer> axioms,
    String text,
    String worldLaws
) implements ProductBoundEntry {

    @Override
    public EntityType entityType() {
        return EntityType.COSM;
    }

    @Override
    public Set<String> cosmSlugs() {
        return CatalogEntry.normalizeSlugs(slug == null ? Set.of() : Set.of(slug));
    }
}
