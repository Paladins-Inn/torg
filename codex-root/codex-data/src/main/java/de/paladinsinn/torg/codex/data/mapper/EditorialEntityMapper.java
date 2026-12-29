/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.mapper;

import de.paladinsinn.torg.codex.data.model.Cosm;
import de.paladinsinn.torg.codex.data.model.Faction;
import de.paladinsinn.torg.codex.data.model.Item;
import de.paladinsinn.torg.codex.data.model.Miracle;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.Perk;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.model.Power;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.model.Race;
import de.paladinsinn.torg.codex.data.model.Shard;
import de.paladinsinn.torg.codex.data.model.Spell;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.model.Tag;
import de.paladinsinn.torg.codex.data.model.Threat;
import de.paladinsinn.torg.codex.data.model.Vehicle;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Applies an authorized editorial state to a managed or new JPA entity (ADR-014). Identity, the editorial
 * revision and the stable slug seed are never taken from the proposal; the writer maintains them. Collection
 * memberships (list members, perk groups and unlocking perks) are never copied from the proposal; only the
 * relationship deltas applied by {@code JpaEditorialRelationships} change them. Element collections are updated in
 * place so Hibernate keeps tracking them.
 */
@Mapper(componentModel = "spring", uses = ValueObjectMapper.class)
public interface EditorialEntityMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Cosm source, @MappingTarget Cosm target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Faction source, @MappingTarget Faction target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Item source, @MappingTarget Item target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Miracle source, @MappingTarget Miracle target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    @Mapping(target = "miracles", ignore = true)
    @Mapping(target = "unlockingPerks", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.MiracleList source, @MappingTarget MiracleList target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    @Mapping(target = "group", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Perk source, @MappingTarget Perk target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.PerkGroup source, @MappingTarget PerkGroup target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Power source, @MappingTarget Power target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    @Mapping(target = "powers", ignore = true)
    @Mapping(target = "unlockingPerks", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.PowerList source, @MappingTarget PowerList target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Race source, @MappingTarget Race target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Shard source, @MappingTarget Shard target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Spell source, @MappingTarget Spell target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    @Mapping(target = "spells", ignore = true)
    @Mapping(target = "unlockingPerks", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.SpellList source, @MappingTarget SpellList target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Tag source, @MappingTarget Tag target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    @Mapping(target = "specialAbilities", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Threat source, @MappingTarget Threat target);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "censor", ignore = true)
    @Mapping(target = "slugSeed", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Vehicle source, @MappingTarget Vehicle target);

    @Mapping(target = "id", ignore = true)
    void update(de.paladinsinn.torg.codex.domain.model.Publication source, @MappingTarget Publication target);

    /** Copies raw special-ability source; the entity's public getter renders it. */
    @AfterMapping
    default void specialAbilities(de.paladinsinn.torg.codex.domain.model.Threat source, @MappingTarget Threat target) {
        var abilities = target.getRawSpecialAbilities();
        abilities.clear();
        if (source.specialAbilities() != null) {
            abilities.putAll(source.specialAbilities());
        }
    }
}
