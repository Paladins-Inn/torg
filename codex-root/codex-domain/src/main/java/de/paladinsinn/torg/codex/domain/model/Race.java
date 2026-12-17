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
 * Framework-independent domain model for a playable or non-human race.
 *
 * <p>{@code slugSeed} is the persisted base of the stable reader slug; {@code null} derives it from the name.
 */
public record Race(
    @NotNull UUID id,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    Set<String> products,
    boolean major,
    Map<String, Integer> attributeLimits,
    String abilities,
    String text,
    String perkText,
    String slugSeed
) implements ProductBoundEntry {

    @Override
    public EntityType entityType() {
        return EntityType.RACE;
    }
}
