/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.core.domain.rules.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Catalog records of every editorial category, fully populated or with every optional value left empty, shared by
 * the {@link EditorialFields} and {@link EditorialCodecs} tests.
 */
final class EditorialFieldsFixtures {
    static final UUID ID = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID OTHER_ID = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    static final UUID WEAPON_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    static final UUID OTHER_WEAPON_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c2");
    static final UUID PARENT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    static final UUID MEMBER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    static final String GROUP_ID = "00000000-0000-0000-0000-0000000000f1";
    static final Set<String> PRODUCTS = Set.of("core-rules");
    static final Set<String> COSMS = Set.of("aysle");

    private EditorialFieldsFixtures() {
    }

    /** All catalog areas the editorial editor supports. */
    static Stream<CatalogArea> supportedAreas() {
        return Arrays.stream(CatalogArea.values()).filter(EditorialFields::supported);
    }

    /** A record of the area with every field filled. */
    static CatalogEntry full(CatalogArea area) {
        DifficultyNumber dn = new DifficultyNumber("Standard", "10");
        Map<String, Integer> skills = Map.of("alteration", 10);
        return switch (area) {
            case COSM -> new Cosm(ID, "aysle", "Aysle", ClearanceLevel.BETA, PRODUCTS,
                    new TreeMap<>(Map.of("Magic", 24, "Social", 16)), "Cosm text", "World laws");
            case RACE -> new Race(ID, "Elf", ClearanceLevel.GAMMA, PRODUCTS, true, Map.of("Dexterity", 13), "Abilities",
                    "Race text", "Racial perks", "elf-seed");
            case PERK -> new Perk(ID, "Quick", ClearanceLevel.ALPHA, PRODUCTS, true, COSMS, GROUP_ID, "Prerequisites",
                    "Perk text", null);
            case PERK_GROUP -> new PerkGroup(ID, "Combat", ClearanceLevel.ALPHA, PRODUCTS, "Group text", "Infos", null);
            case SPELL -> new Spell(ID, "Fireball", ClearanceLevel.ALPHA, PRODUCTS, "Magic 12", skills, "1 action", dn,
                    "50 m", "Instant", "Spell text", null);
            case MIRACLE -> new Miracle(ID, "Heal", ClearanceLevel.ALPHA, PRODUCTS, "Spirit 10", skills, "1 round", dn,
                    "Touch", "Permanent", "Miracle text", null);
            case POWER -> new Power(ID, "Blast", ClearanceLevel.ALPHA, PRODUCTS, "Social 9", skills, "1 action", dn,
                    "10 m", "Instant", "Power text", "Enhancements", "Limitations", null);
            case SPELL_LIST -> new SpellList(ID, "Fire magic", ClearanceLevel.ALPHA, PRODUCTS, COSMS, Set.of("arcane"),
                    List.of(MEMBER_ID), "List text", "Notes", "Disabled", null);
            case MIRACLE_LIST -> new MiracleList(ID, "Healing", ClearanceLevel.ALPHA, PRODUCTS, COSMS, Set.of("faith"),
                    List.of(MEMBER_ID), "List text", "Notes", "Disabled", null);
            case POWER_LIST -> new PowerList(ID, "Blasting", ClearanceLevel.ALPHA, PRODUCTS, COSMS, Set.of("psionic"),
                    List.of(MEMBER_ID), "List text", "Notes", "Disabled", null);
            case ITEM -> new Item(ID, "Sword", ClearanceLevel.ALPHA, PRODUCTS, "Melee", COSMS, "10", "12", 300L, 12,
                    "+2", "3", "5 m", "Features", "Additional features", "Item text", null);
            case VEHICLE -> new Vehicle(ID, "Car", ClearanceLevel.ALPHA, PRODUCTS, "Ground", COSMS, "23", true, "Fast",
                    "14", "-1", "Large", "4", "1", "3", "15", 5000L, 15, List.of(new VehicleWeapon(WEAPON_ID, "100", "2")),
                    "Vehicle text", null);
            case SHARD -> new Shard(ID, "Stone", ClearanceLevel.ALPHA, PRODUCTS, COSMS, "10", "12", "Purpose",
                    "Shard text", "Powers", "Restrictions", null);
            case THREAT -> new Threat(ID, "Orc", ClearanceLevel.ALPHA, PRODUCTS, COSMS, true, "Raider", "Quote",
                    "Threat text", "8", "9", "7", "6", "10", Map.of("melee", "12"), "8", "4", "2", "11", "10", "3",
                    List.of("Axe", "Shield"), List.of("Brute"), "2", Map.of("Rage", "Furious"), null);
            case FACTION -> new Faction(ID, "syn-faction", "Syn Faction", ClearanceLevel.ALPHA, PRODUCTS, "aysle",
                    "Syn Archive", "Faction text", WEAPON_ID, MEMBER_ID, OTHER_ID);
            case PUBLICATION -> new Publication(ID, "core-rules", "Core Rules", 123, "Ulisses", Set.of(456, 123));
            case TAG -> new Tag(ID, "Magic", ClearanceLevel.ALPHA, PARENT_ID, null);
            default -> throw new IllegalArgumentException("No editorial fixture for " + area);
        };
    }

    /** A record of the area with only its identity set; optional texts and references are {@code null}. */
    static CatalogEntry sparse(CatalogArea area) {
        return switch (area) {
            case COSM -> new Cosm(ID, null, null, null, null, Map.of(), null, null);
            case RACE -> new Race(ID, null, null, null, false, Map.of(), null, null, null, null);
            case PERK -> new Perk(ID, null, null, null, false, null, null, null, null, null);
            case PERK_GROUP -> new PerkGroup(ID, null, null, null, null, null, null);
            case SPELL -> new Spell(ID, null, null, null, null, Map.of(), null, null, null, null, null, null);
            case MIRACLE -> new Miracle(ID, null, null, null, null, Map.of(), null, null, null, null, null, null);
            case POWER -> new Power(ID, null, null, null, null, Map.of(), null, null, null, null, null, null, null, null);
            case SPELL_LIST -> new SpellList(ID, null, null, null, null, null, null, null, null, null, null);
            case MIRACLE_LIST -> new MiracleList(ID, null, null, null, null, null, null, null, null, null, null);
            case POWER_LIST -> new PowerList(ID, null, null, null, null, null, null, null, null, null, null);
            case ITEM -> new Item(ID, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                    null, null);
            case VEHICLE -> new Vehicle(ID, null, null, null, null, null, null, false, null, null, null, null, null, null,
                    null, null, null, null, List.of(), null, null);
            case SHARD -> new Shard(ID, null, null, null, null, null, null, null, null, null, null, null);
            case THREAT -> new Threat(ID, null, null, null, null, false, null, null, null, null, null, null, null, null,
                    Map.of(), null, null, null, null, null, null, null, null, null, Map.of(), null);
            case FACTION -> new Faction(ID, null, null, null, null, null, null, null, null, null, null);
            case PUBLICATION -> new Publication(ID, null, null, 0, null, null);
            case TAG -> new Tag(ID, null, null, null, null);
            default -> throw new IllegalArgumentException("No editorial fixture for " + area);
        };
    }
}
