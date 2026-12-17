/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.validation.constraints.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Framework-independent domain model for a hierarchical categorisation tag.
 *
 * <p>{@code slugSeed} is the persisted base of the stable reader slug; {@code null} derives it from the name.
 */
public record Tag(
    @NotNull UUID id,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    UUID parent,
    String slugSeed
) implements CatalogEntry {

    @Override
    public CatalogArea catalogArea() {
        return CatalogArea.TAG;
    }

    @Override
    public Optional<ClearanceLevel> clearance() {
        return Optional.ofNullable(clearanceLevel);
    }
}
