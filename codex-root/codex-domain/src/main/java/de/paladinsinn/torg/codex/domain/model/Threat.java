/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.markup.EntityType;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Framework-independent domain model for a threat (NPC, creature, antagonist).
 *
 * <p>Collection/map ordering (notably {@code specialAbilities}) is preserved by
 * the mapping/persistence adapters.
 *
 * <p>{@code slugSeed} is the persisted base of the stable reader slug; {@code null} derives it from the name.
 */
public record Threat(
    @NotNull UUID id,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    Set<String> products,
    Set<String> cosms,
    boolean unique,
    String subName,
    String quote,
    String text,
    String charisma,
    String dexterity,
    String mind,
    String spirit,
    String strength,
    Map<String, String> skills,
    String moveWalk,
    String moveFly,
    String moveSwim,
    String tough,
    String shock,
    String wounds,
    List<String> equipment,
    List<String> perks,
    String possibilities,
    Map<String, String> specialAbilities,
    String slugSeed
) implements ProductBoundEntry {

    @Override
    public EntityType entityType() {
        return EntityType.THREAT;
    }

    @Override
    public Set<String> cosmSlugs() {
        return CatalogEntry.normalizeSlugs(cosms);
    }
}
