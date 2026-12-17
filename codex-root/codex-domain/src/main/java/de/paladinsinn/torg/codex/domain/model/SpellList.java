/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.markup.EntityType;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Framework-independent domain model for a named collection of spells.
 *
 * <p>{@code slugSeed} is the persisted base of the stable reader slug; {@code null} derives it from the name.
 */
public record SpellList(
    @NotNull UUID id,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    Set<String> products,
    Set<String> cosms,
    Set<String> unlockingPerks,
    List<UUID> spells,
    String text,
    String notes,
    String disableIf,
    String slugSeed
) implements ProductBoundEntry, ReferencesEntries<SpellList> {

    @Override
    public EntityType entityType() {
        return EntityType.SPELL_LIST;
    }

    @Override
    public EntityType referencedType() {
        return EntityType.SPELL;
    }

    @Override
    public List<UUID> referencedEntries() {
        return spells == null ? List.of() : spells;
    }

    @Override
    public SpellList withReferencedEntries(List<UUID> referencedEntries) {
        return new SpellList(id, name, clearanceLevel, products, cosms, unlockingPerks, referencedEntries, text, notes, disableIf, slugSeed);
    }

    @Override
    public Set<String> cosmSlugs() {
        return CatalogEntry.normalizeSlugs(cosms);
    }
}
