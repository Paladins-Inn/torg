/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery.Snapshot;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.access.PublicEntry;
import de.paladinsinn.torg.codex.domain.access.PublicMiracleList;
import de.paladinsinn.torg.codex.domain.access.PublicPowerList;
import de.paladinsinn.torg.codex.domain.access.PublicPublication;
import de.paladinsinn.torg.codex.domain.access.PublicSpell;
import de.paladinsinn.torg.codex.domain.access.PublicSpellList;
import de.paladinsinn.torg.codex.domain.access.PublicTag;
import de.paladinsinn.torg.codex.domain.access.PublicTeaser;
import de.paladinsinn.torg.codex.domain.access.PublicVehicle;
import de.paladinsinn.torg.codex.domain.access.PublicVehicleWeapon;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.memory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The public state of the catalog entries for other systems (ADR-003, ADR-019): it reads as an anonymous reader, names
 * only granted members, and lists every entry.
 */
class CatalogEntrySnapshotServiceTest {
    private static final String FREE = OwnedProducts.FREE_TIER;
    private static final String BOOK = "sourcebook-syn";
    private static final Spell OPEN = spell("SYN Open", FREE);
    private static final Spell LOCKED = spell("SYN Locked", BOOK);
    private static final Item SWORD = new Item(id("item:sword"), "SYN Sword", null, Set.of(FREE), null, null, null,
            null, null, null, null, null, null, null, null, "SYN text", null);
    private static final Publication BOOK_PUBLICATION = new Publication(id("publication:book"), BOOK, "SYN Book", 4711,
            null, Set.of(4711));
    private static final Publication CORE = new Publication(id("publication:core"), FREE, "SYN Core", 1, null,
            Set.of(1));
    private static final Tag TAG = new Tag(id("tag:a"), "SYN Tag", null, null, null);
    private static final Tag NAMELESS = new Tag(id("tag:b"), null, null, null, null);

    private final EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
    private CatalogEntrySnapshotService service;

    private static Spell spell(final String name, final String product) {
        return new Spell(id("spell:" + name), name, null, Set.of(product), null, null, null, null, null, null,
                "SYN text", null);
    }

    private static <T extends ProductBoundEntry> RestrictedCatalogQuery<T> every(final EntityType type,
                                                                                final List<T> records) {
        return new RestrictedCatalogQueryService<>(type, memory(records), OwnedProducts::anonymous, (area, id, name) -> {
        }, new CatalogAccessPolicy(), CatalogUsageObserver.NO_OP, () -> new EditorialScope.Grants(true, Set.of()));
    }

    @BeforeEach
    void setUp() {
        when(writer.revision(any(), any())).thenReturn(OptionalLong.of(7));
        Map<CatalogArea, RestrictedCatalogQuery<? extends ProductBoundEntry>> entries = new HashMap<>();
        entries.put(CatalogArea.SPELL, every(EntityType.SPELL, List.of(OPEN, LOCKED)));
        entries.put(CatalogArea.COSM, every(EntityType.COSM, List.<Cosm>of()));
        service = new CatalogEntrySnapshotService(entries, Map.of(CatalogArea.SPELL, memory(List.of(OPEN, LOCKED))::findAllById,
                CatalogArea.ITEM, memory(List.of(SWORD))::findAllById),
                new CatalogQueryService<>(memory(List.of(BOOK_PUBLICATION, CORE))),
                new CatalogQueryService<>(memory(List.of(TAG, NAMELESS))), writer, new CatalogAccessPolicy());
    }

    @Test
    void anEntryIsReadWithItsRevisionAsAnAnonymousReaderSeesIt() {
        assertThat(service.find(CatalogArea.SPELL, OPEN.id())).get().returns(7L, Snapshot::revision)
                .satisfies(found -> assertThat(((PublicSpell) found.state()).text()).isEqualTo("SYN text"));
        assertThat(service.find(CatalogArea.SPELL, LOCKED.id())).get()
                .satisfies(found -> assertThat(((PublicSpell) found.state()).text()).isNull());
        assertThat(service.find(CatalogArea.PUBLICATION, CORE.id())).get()
                .returns(PublicPublication.of(CORE), Snapshot::state);
        assertThat(service.find(CatalogArea.TAG, TAG.id())).get().returns(PublicTag.of(TAG), Snapshot::state);
    }

    @Test
    void unknownEntriesEntriesWithoutRevisionAndForeignAreasHaveNoSnapshot() {
        when(writer.revision(CatalogArea.SPELL, LOCKED.id())).thenReturn(OptionalLong.empty());

        assertThat(service.find(CatalogArea.SPELL, LOCKED.id())).isEmpty();
        assertThat(service.find(CatalogArea.SPELL, id("missing"))).isEmpty();
        assertThat(service.find(CatalogArea.RACE, OPEN.id())).as("no query of the area").isEmpty();
        assertThat(service.find(CatalogArea.COSM, OPEN.id())).as("the cosms belong to the other query").isEmpty();
        assertThat(service.find(CatalogArea.DECK, OPEN.id())).isEmpty();
    }

    @Test
    void everyAreaIsReducedToItsAllowListRecord() {
        Set<String> free = Set.of(FREE);
        List<CatalogEntry> entries = List.of(
                new Race(id("race"), "SYN", null, free, false, null, null, null, null, null),
                new Perk(id("perk"), "SYN", null, free, false, null, null, null, null, null),
                new PerkGroup(id("group"), "SYN", null, free, null, null, null), OPEN,
                new Miracle(id("miracle"), "SYN", null, free, null, null, null, null, null, null, null, null),
                new Power(id("power"), "SYN", null, free, null, null, null, null, null, null, null, null, null, null),
                SWORD, new Shard(id("shard"), "SYN", null, free, null, null, null, null, null, null, null, null),
                new Threat(id("threat"), "SYN", null, free, null, false, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null, null, null), BOOK_PUBLICATION, TAG);

        assertThat(entries).allSatisfy(entry -> assertThat(service.lastStateOf(entry)).get()
                .returns(entry.id(), PublicEntry::id));
        assertThat(service.lastStateOf(new Faction(id("faction"), "syn", "SYN", null, free, null, null, null, null,
                null, null))).as("the factions belong to the other query").isEmpty();
        assertThat(service.lastStateOf(spell("SYN Unassigned", " "))).isEmpty();
    }

    @Test
    void aListNamesOnlyTheMembersThatAnAnonymousReaderMayRead() {
        List<UUID> members = Arrays.asList(OPEN.id(), LOCKED.id(), null, id("missing"));
        var spells = new SpellList(id("list:spells"), "SYN", null, Set.of(FREE), null, null, members, null, null, null,
                null);
        var miracles = new MiracleList(id("list:miracles"), "SYN", null, Set.of(FREE), null, null, List.of(id("m")),
                null, null, null, null);
        var powers = new PowerList(id("list:powers"), "SYN", null, Set.of(FREE), null, null, null, null, null, null,
                null);

        assertThat(((PublicSpellList) service.lastStateOf(spells).orElseThrow()).spells()).containsExactly(OPEN.id());
        assertThat(((PublicMiracleList) service.lastStateOf(miracles).orElseThrow()).miracles())
                .as("without a read of the members, none is granted").isEmpty();
        assertThat(((PublicPowerList) service.lastStateOf(powers).orElseThrow()).powers()).isEmpty();
    }

    @Test
    void aVehicleNamesOnlyTheWeaponsOfGrantedItems() {
        var vehicle = new Vehicle(id("vehicle"), "SYN", null, Set.of(FREE), null, null, null, false, null, null, null,
                null, null, null, null, null, null, null, Arrays.asList(new VehicleWeapon(SWORD.id(), null, "1"),
                new VehicleWeapon(id("item:missing"), null, "1"), new VehicleWeapon(null, null, null), null), null,
                null);
        var unarmed = new Vehicle(id("unarmed"), "SYN", null, Set.of(FREE), null, null, null, false, null, null, null,
                null, null, null, null, null, null, null, null, null, null);

        assertThat(((PublicVehicle) service.lastStateOf(vehicle).orElseThrow()).weaponry())
                .containsExactly(new PublicVehicleWeapon(SWORD.id(), null, "1"));
        assertThat(((PublicVehicle) service.lastStateOf(unarmed).orElseThrow()).weaponry()).isEmpty();
    }

    @Test
    void onlyALockedProductBoundEntryHasATeaser() {
        assertThat(service.teaserOf(CatalogArea.SPELL, LOCKED.id())).contains(new PublicTeaser(LOCKED.id(),
                "SYN Locked", "spell", List.of(new PublicTeaser.Product(BOOK, "SYN Book",
                        "https://www.drivethrurpg.com/product/4711"))));
        assertThat(service.teaserOf(CatalogArea.SPELL, OPEN.id())).isEmpty();
        assertThat(service.teaserOf(CatalogArea.PUBLICATION, BOOK_PUBLICATION.id())).isEmpty();
        assertThat(service.teaserOf(CatalogArea.SPELL, id("missing"))).isEmpty();
    }

    @Test
    void everyEntryOfAnAreaIsListedSortedByName() {
        assertThat(service.areas()).hasSize(15).startsWith(CatalogArea.PUBLICATION, CatalogArea.TAG)
                .doesNotContain(CatalogArea.FACTION, CatalogArea.COSM, CatalogArea.DECK);
        assertThat(service.ids(CatalogArea.SPELL)).containsExactlyInAnyOrder(OPEN.id(), LOCKED.id());
        assertThat(service.ids(CatalogArea.PUBLICATION)).containsExactly(BOOK_PUBLICATION.id(), CORE.id());
        assertThat(service.ids(CatalogArea.TAG)).containsExactly(TAG.id(), NAMELESS.id());
        assertThat(service.ids(CatalogArea.RACE)).isEmpty();
        assertThat(service.ids(CatalogArea.COSM)).isEmpty();
    }
}
