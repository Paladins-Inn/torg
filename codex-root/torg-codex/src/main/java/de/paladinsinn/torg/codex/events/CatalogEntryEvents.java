/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.codex.domain.access.PublicItem;
import de.paladinsinn.torg.codex.domain.access.PublicMiracle;
import de.paladinsinn.torg.codex.domain.access.PublicMiracleList;
import de.paladinsinn.torg.codex.domain.access.PublicPerk;
import de.paladinsinn.torg.codex.domain.access.PublicPerkGroup;
import de.paladinsinn.torg.codex.domain.access.PublicPower;
import de.paladinsinn.torg.codex.domain.access.PublicPowerList;
import de.paladinsinn.torg.codex.domain.access.PublicPublication;
import de.paladinsinn.torg.codex.domain.access.PublicRace;
import de.paladinsinn.torg.codex.domain.access.PublicShard;
import de.paladinsinn.torg.codex.domain.access.PublicSpell;
import de.paladinsinn.torg.codex.domain.access.PublicSpellList;
import de.paladinsinn.torg.codex.domain.access.PublicTag;
import de.paladinsinn.torg.codex.domain.access.PublicThreat;
import de.paladinsinn.torg.codex.domain.access.PublicVehicle;
import de.paladinsinn.torg.codex.domain.access.PublicEntry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

/** The event classes of the catalog areas besides the factions and the cosms (ADR-003, event catalogue). */
final class CatalogEntryEvents {
    /**
     * Creates one event of an area.
     */
    @FunctionalInterface
    interface Factory {
        /**
         * @param revision the revision of the entry
         * @param deleted  the time of the deletion, or {@code null}
         * @param data     the public state; an allow-list record of the area
         * @param ttl      the time to live of the message
         * @return the event
         */
        CatalogEntryEvent create(long revision, OffsetDateTime deleted, PublicEntry data, Duration ttl);
    }

    /**
     * The three events of an area.
     *
     * @param created the factory of the event of a new entry
     * @param updated the factory of the event of a changed or repeated entry
     * @param deleted the factory of the event of a deleted entry
     */
    record Factories(Factory created, Factory updated, Factory deleted) {
    }

    private static final Map<CatalogArea, Factories> BY_AREA = Map.ofEntries(
            Map.entry(CatalogArea.RACE, new Factories(
                    (revision, deleted, data, ttl) -> new RaceCreatedV1(revision, deleted, (PublicRace) data, ttl),
                    (revision, deleted, data, ttl) -> new RaceUpdatedV1(revision, deleted, (PublicRace) data, ttl),
                    (revision, deleted, data, ttl) -> new RaceDeletedV1(revision, deleted, (PublicRace) data, ttl))),
            Map.entry(CatalogArea.PERK, new Factories(
                    (revision, deleted, data, ttl) -> new PerkCreatedV1(revision, deleted, (PublicPerk) data, ttl),
                    (revision, deleted, data, ttl) -> new PerkUpdatedV1(revision, deleted, (PublicPerk) data, ttl),
                    (revision, deleted, data, ttl) -> new PerkDeletedV1(revision, deleted, (PublicPerk) data, ttl))),
            Map.entry(CatalogArea.PERK_GROUP, new Factories(
                    (revision, deleted, data, ttl) -> new PerkGroupCreatedV1(revision, deleted, (PublicPerkGroup) data, ttl),
                    (revision, deleted, data, ttl) -> new PerkGroupUpdatedV1(revision, deleted, (PublicPerkGroup) data, ttl),
                    (revision, deleted, data, ttl) -> new PerkGroupDeletedV1(revision, deleted, (PublicPerkGroup) data, ttl))),
            Map.entry(CatalogArea.SPELL, new Factories(
                    (revision, deleted, data, ttl) -> new SpellCreatedV1(revision, deleted, (PublicSpell) data, ttl),
                    (revision, deleted, data, ttl) -> new SpellUpdatedV1(revision, deleted, (PublicSpell) data, ttl),
                    (revision, deleted, data, ttl) -> new SpellDeletedV1(revision, deleted, (PublicSpell) data, ttl))),
            Map.entry(CatalogArea.SPELL_LIST, new Factories(
                    (revision, deleted, data, ttl) -> new SpellListCreatedV1(revision, deleted, (PublicSpellList) data, ttl),
                    (revision, deleted, data, ttl) -> new SpellListUpdatedV1(revision, deleted, (PublicSpellList) data, ttl),
                    (revision, deleted, data, ttl) -> new SpellListDeletedV1(revision, deleted, (PublicSpellList) data, ttl))),
            Map.entry(CatalogArea.MIRACLE, new Factories(
                    (revision, deleted, data, ttl) -> new MiracleCreatedV1(revision, deleted, (PublicMiracle) data, ttl),
                    (revision, deleted, data, ttl) -> new MiracleUpdatedV1(revision, deleted, (PublicMiracle) data, ttl),
                    (revision, deleted, data, ttl) -> new MiracleDeletedV1(revision, deleted, (PublicMiracle) data, ttl))),
            Map.entry(CatalogArea.MIRACLE_LIST, new Factories(
                    (revision, deleted, data, ttl) -> new MiracleListCreatedV1(revision, deleted, (PublicMiracleList) data, ttl),
                    (revision, deleted, data, ttl) -> new MiracleListUpdatedV1(revision, deleted, (PublicMiracleList) data, ttl),
                    (revision, deleted, data, ttl) -> new MiracleListDeletedV1(revision, deleted, (PublicMiracleList) data, ttl))),
            Map.entry(CatalogArea.POWER, new Factories(
                    (revision, deleted, data, ttl) -> new PowerCreatedV1(revision, deleted, (PublicPower) data, ttl),
                    (revision, deleted, data, ttl) -> new PowerUpdatedV1(revision, deleted, (PublicPower) data, ttl),
                    (revision, deleted, data, ttl) -> new PowerDeletedV1(revision, deleted, (PublicPower) data, ttl))),
            Map.entry(CatalogArea.POWER_LIST, new Factories(
                    (revision, deleted, data, ttl) -> new PowerListCreatedV1(revision, deleted, (PublicPowerList) data, ttl),
                    (revision, deleted, data, ttl) -> new PowerListUpdatedV1(revision, deleted, (PublicPowerList) data, ttl),
                    (revision, deleted, data, ttl) -> new PowerListDeletedV1(revision, deleted, (PublicPowerList) data, ttl))),
            Map.entry(CatalogArea.ITEM, new Factories(
                    (revision, deleted, data, ttl) -> new ItemCreatedV1(revision, deleted, (PublicItem) data, ttl),
                    (revision, deleted, data, ttl) -> new ItemUpdatedV1(revision, deleted, (PublicItem) data, ttl),
                    (revision, deleted, data, ttl) -> new ItemDeletedV1(revision, deleted, (PublicItem) data, ttl))),
            Map.entry(CatalogArea.VEHICLE, new Factories(
                    (revision, deleted, data, ttl) -> new VehicleCreatedV1(revision, deleted, (PublicVehicle) data, ttl),
                    (revision, deleted, data, ttl) -> new VehicleUpdatedV1(revision, deleted, (PublicVehicle) data, ttl),
                    (revision, deleted, data, ttl) -> new VehicleDeletedV1(revision, deleted, (PublicVehicle) data, ttl))),
            Map.entry(CatalogArea.SHARD, new Factories(
                    (revision, deleted, data, ttl) -> new ShardCreatedV1(revision, deleted, (PublicShard) data, ttl),
                    (revision, deleted, data, ttl) -> new ShardUpdatedV1(revision, deleted, (PublicShard) data, ttl),
                    (revision, deleted, data, ttl) -> new ShardDeletedV1(revision, deleted, (PublicShard) data, ttl))),
            Map.entry(CatalogArea.THREAT, new Factories(
                    (revision, deleted, data, ttl) -> new ThreatCreatedV1(revision, deleted, (PublicThreat) data, ttl),
                    (revision, deleted, data, ttl) -> new ThreatUpdatedV1(revision, deleted, (PublicThreat) data, ttl),
                    (revision, deleted, data, ttl) -> new ThreatDeletedV1(revision, deleted, (PublicThreat) data, ttl))),
            Map.entry(CatalogArea.PUBLICATION, new Factories(
                    (revision, deleted, data, ttl) -> new PublicationCreatedV1(revision, deleted, (PublicPublication) data, ttl),
                    (revision, deleted, data, ttl) -> new PublicationUpdatedV1(revision, deleted, (PublicPublication) data, ttl),
                    (revision, deleted, data, ttl) -> new PublicationDeletedV1(revision, deleted, (PublicPublication) data, ttl))),
            Map.entry(CatalogArea.TAG, new Factories(
                    (revision, deleted, data, ttl) -> new TagCreatedV1(revision, deleted, (PublicTag) data, ttl),
                    (revision, deleted, data, ttl) -> new TagUpdatedV1(revision, deleted, (PublicTag) data, ttl),
                    (revision, deleted, data, ttl) -> new TagDeletedV1(revision, deleted, (PublicTag) data, ttl))));

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private CatalogEntryEvents() {
    }

    /**
     * Returns the events of an area.
     *
     * @param area the catalog area
     * @return the factories; empty for the factions, the cosms, and the card decks
     */
    static Optional<Factories> of(final CatalogArea area) {
        return Optional.ofNullable(BY_AREA.get(area));
    }
}
