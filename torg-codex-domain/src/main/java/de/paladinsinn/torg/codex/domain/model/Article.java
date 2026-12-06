/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.validation.constraints.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Framework-independent domain model for a standalone article
 * (credits, changelog, rules clarifications).
 *
 * <p>Carries the raw, un-rendered {@code text}; product-gate censorship/markup
 * rendering remains an adapter concern.
 *
 * <p>{@code slugSeed} is the persisted base of the stable reader slug; {@code null} derives it from the name.
 */
public record Article(
    @NotNull UUID id,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    String text,
    String slugSeed
) implements CatalogEntry {

    @Override
    public CatalogArea catalogArea() {
        return CatalogArea.ARTICLE;
    }

    @Override
    public Optional<ClearanceLevel> clearance() {
        return Optional.ofNullable(clearanceLevel);
    }
}
