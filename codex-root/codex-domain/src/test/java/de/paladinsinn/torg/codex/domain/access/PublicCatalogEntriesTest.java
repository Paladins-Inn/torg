/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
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
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.domain.rules.DifficultyNumber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The allow-list records of the catalog areas for other systems (ADR-003, ADR-019): an anonymous reader's view, the
 * censoring proof against the owner of the publication, the teaser, and the unassigned entry.
 */
class PublicCatalogEntriesTest {
    private static final CatalogAccessPolicy POLICY = new CatalogAccessPolicy();
    private static final String FREE = OwnedProducts.FREE_TIER;
    private static final String BOOK = "sourcebook-syn";
    private static final String GATED = "Open. <IF:" + BOOK + ">SECRET passage</IF>";
    private static final String FREE_TEXT = "SYN <IF:" + FREE + ">free</IF> text.";
    private static final UUID ID = new UUID(7, 1);
    private static final UUID MEMBER = new UUID(7, 2);
    private static final UUID HIDDEN = new UUID(7, 3);
    private static final Set<String> OWNER = Set.of(FREE, BOOK);

    /**
     * One catalog area: its entry with the given products and the given text in every text field, its reduction, and
     * the text field of the public part.
     *
     * @param area    the name of the area
     * @param entry   creates the entry
     * @param reduce  reduces the entry to its public part
     * @param text    the text field of the public part
     */
    record Area(String area, BiFunction<Set<String>, String, ProductBoundEntry> entry,
                Function<ProductBoundEntry, Optional<? extends PublicEntry>> reduce, Function<PublicEntry, String> text) {
        @Override
        public String toString() {
            return area;
        }
    }

    private static boolean granted(final UUID id) {
        return MEMBER.equals(id);
    }

    static Stream<Area> areas() {
        Map<String, Integer> numbers = new HashMap<>(Map.of("Charisma", 10));
        numbers.put(null, 1);
        numbers.put("Mind", null);
        DifficultyNumber dn = new DifficultyNumber("Standard", "10");
        List<UUID> members = Arrays.asList(MEMBER, HIDDEN, null, MEMBER);
        return Stream.of(
                new Area("race", (products, text) -> new Race(ID, "SYN Race", ClearanceLevel.ALPHA, products, true,
                        numbers, text, text, text, null),
                        entry -> PublicRace.of((Race) entry, POLICY), state -> ((PublicRace) state).text()),
                new Area("perk", (products, text) -> new Perk(ID, "SYN Perk", null, products, true,
                        Set.of("syn-cosm", " "), text, text, text, null),
                        entry -> PublicPerk.of((Perk) entry, POLICY), state -> ((PublicPerk) state).text()),
                new Area("perk-group", (products, text) -> new PerkGroup(ID, "SYN Group", null, products, text, text,
                        null), entry -> PublicPerkGroup.of((PerkGroup) entry, POLICY),
                        state -> ((PublicPerkGroup) state).text()),
                new Area("spell", (products, text) -> new Spell(ID, "SYN Spell", null, products, text, numbers, text,
                        dn, text, text, text, null),
                        entry -> PublicSpell.of((Spell) entry, POLICY), state -> ((PublicSpell) state).text()),
                new Area("spell-list", (products, text) -> new SpellList(ID, "SYN Spells", null, products,
                        Set.of("syn-cosm"), Set.of("syn-perk"), members, text, text, BOOK, null),
                        entry -> PublicSpellList.of((SpellList) entry, POLICY, PublicCatalogEntriesTest::granted),
                        state -> ((PublicSpellList) state).text()),
                new Area("miracle", (products, text) -> new Miracle(ID, "SYN Miracle", null, products, text, numbers,
                        text, null, text, text, text, null),
                        entry -> PublicMiracle.of((Miracle) entry, POLICY), state -> ((PublicMiracle) state).text()),
                new Area("miracle-list", (products, text) -> new MiracleList(ID, "SYN Miracles", null, products, null,
                        null, members, text, text, null, null),
                        entry -> PublicMiracleList.of((MiracleList) entry, POLICY, PublicCatalogEntriesTest::granted),
                        state -> ((PublicMiracleList) state).text()),
                new Area("power", (products, text) -> new Power(ID, "SYN Power", null, products, text, null, text, dn,
                        text, text, text, text, text, null),
                        entry -> PublicPower.of((Power) entry, POLICY), state -> ((PublicPower) state).text()),
                new Area("power-list", (products, text) -> new PowerList(ID, "SYN Powers", null, products, null, null,
                        null, text, text, null, null),
                        entry -> PublicPowerList.of((PowerList) entry, POLICY, PublicCatalogEntriesTest::granted),
                        state -> ((PublicPowerList) state).text()),
                new Area("item", (products, text) -> new Item(ID, "SYN Item", null, products, text, null, text, text,
                        10L, 2, text, text, text, text, text, text, null),
                        entry -> PublicItem.of((Item) entry, POLICY), state -> ((PublicItem) state).text()),
                new Area("vehicle", (products, text) -> new Vehicle(ID, "SYN Vehicle", null, products, text, null,
                        text, true, text, text, text, text, text, text, text, text, 10L, 2,
                        Arrays.asList(new VehicleWeapon(MEMBER, text, "2"), new VehicleWeapon(HIDDEN, text, "1"),
                                new VehicleWeapon(null, text, "1"), null), text, null),
                        entry -> PublicVehicle.of((Vehicle) entry, POLICY, PublicCatalogEntriesTest::granted),
                        state -> ((PublicVehicle) state).text()),
                new Area("shard", (products, text) -> new Shard(ID, "SYN Shard", null, products, null, text, text,
                        text, text, text, text, null),
                        entry -> PublicShard.of((Shard) entry, POLICY), state -> ((PublicShard) state).text()),
                new Area("threat", (products, text) -> new Threat(ID, "SYN Threat", null, products, null, true, text,
                        text, text, text, text, text, text, text, Map.of("Fire combat", text), text, text, text, text,
                        text, text, Arrays.asList(text, null), List.of(text), text, Map.of("Bite", text), null),
                        entry -> PublicThreat.of((Threat) entry, POLICY), state -> ((PublicThreat) state).text()));
    }

    @ParameterizedTest
    @MethodSource("areas")
    void aGatedTextDiffersBetweenTheAnonymousReaderAndTheOwner(final Area area) {
        ProductBoundEntry entry = area.entry().apply(Set.of(FREE, BOOK), GATED);
        PublicEntry anonymous = area.reduce().apply(entry).orElseThrow();
        String owner = new ConditionalBlockProcessor().process(GATED, OWNER);

        assertThat(owner).as("the owner reads the gated passage").contains("SECRET passage");
        assertThat(area.text().apply(anonymous)).as("the anonymous reader does not").isNull();
        assertThat(anonymous.toString()).doesNotContain("SECRET");
        assertThat(anonymous.id()).isEqualTo(ID);
        assertThat(anonymous.name()).isEqualTo(entry.name());
        assertThat(anonymous.slug()).isEqualTo(entry.slug());
    }

    @ParameterizedTest
    @MethodSource("areas")
    void aFreeTextKeepsItsFreeConditionsResolved(final Area area) {
        PublicEntry state = area.reduce().apply(area.entry().apply(Set.of(FREE), FREE_TEXT)).orElseThrow();

        assertThat(area.text().apply(state)).isEqualTo("SYN free text.");
        assertThat(state.toString()).doesNotContain("<IF:").doesNotContain(HIDDEN.toString());
    }

    @ParameterizedTest
    @MethodSource("areas")
    void aBoundEntryKeepsOnlyItsIdentifiersAndPublications(final Area area) {
        ProductBoundEntry entry = area.entry().apply(Set.of(BOOK), "SECRET");
        PublicEntry state = area.reduce().apply(entry).orElseThrow();

        assertThat(POLICY.decide(entry, OwnedProducts.of(OWNER))).as("the owner reads the entry")
                .isEqualTo(AccessDecision.GRANTED);
        assertThat(state.toString()).doesNotContain("SECRET").contains("restricted=true")
                .contains("publications=[" + BOOK + "]").doesNotContain(MEMBER.toString());
        assertThat(area.text().apply(state)).isNull();
    }

    @ParameterizedTest
    @MethodSource("areas")
    void anUnassignedEntryHasNoPublicPart(final Area area) {
        assertThat(area.reduce().apply(area.entry().apply(Set.of(), FREE_TEXT))).isEmpty();
    }

    @Test
    void aGrantedEntryKeepsItsAllowedValuesAndDropsHiddenReferences() {
        Map<String, Integer> limits = new HashMap<>(Map.of("Charisma", 10));
        limits.put(null, 1);
        limits.put("Mind", null);
        var race = PublicRace.of(new Race(ID, "SYN Race", ClearanceLevel.BETA, Set.of(FREE, BOOK), true, limits, "A",
                null, " ", null), POLICY).orElseThrow();
        assertThat(race).isEqualTo(new PublicRace(ID, "syn-race", "SYN Race", false, List.of(FREE, BOOK), "BETA", true,
                new java.util.TreeMap<>(Map.of("Charisma", 10)), "A", null, null));

        var list = PublicSpellList.of(new SpellList(ID, "SYN Spells", null, Set.of(FREE), null, null,
                Arrays.asList(MEMBER, HIDDEN, null, MEMBER), null, null, null, null), POLICY,
                PublicCatalogEntriesTest::granted).orElseThrow();
        assertThat(list.spells()).containsExactly(MEMBER);
        assertThat(list.cosms()).isEmpty();
        assertThat(list.clearance()).isNull();

        var vehicle = PublicVehicle.of(new Vehicle(ID, "SYN Vehicle", null, Set.of(FREE), null, null, null, false, null,
                null, null, null, null, null, null, null, null, null, Arrays.asList(new VehicleWeapon(MEMBER, "Ammo",
                        "<IF:" + BOOK + ">2</IF>"), new VehicleWeapon(HIDDEN, null, null), new VehicleWeapon(null, null,
                        null), null), null, null), POLICY, PublicCatalogEntriesTest::granted).orElseThrow();
        assertThat(vehicle.weaponry()).containsExactly(new PublicVehicleWeapon(MEMBER, "Ammo", null));
        assertThat(PublicVehicle.of(new Vehicle(ID, "SYN Vehicle", null, Set.of(FREE), null, null, null, false, null,
                null, null, null, null, null, null, null, null, null, null, null, null), POLICY,
                PublicCatalogEntriesTest::granted).orElseThrow().weaponry()).isEmpty();

        var threat = PublicThreat.of(new Threat(ID, "SYN Threat", null, Set.of(FREE), null, false, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null),
                POLICY).orElseThrow();
        assertThat(threat.skills()).isEmpty();
        assertThat(threat.equipment()).isEmpty();
        Map<String, String> abilities = new HashMap<>(Map.of("Bite", "Free", "Claw", GATED));
        abilities.put(null, "Free");
        assertThat(PublicEntries.textMap(false, abilities)).containsExactly(Map.entry("Bite", "Free"));
        assertThat(PublicEntries.numbers(false, null)).isEmpty();
    }

    @Test
    void theDifficultyNumberIsSplitIntoItsLevelAndText() {
        DifficultyNumber dn = new DifficultyNumber("Hard", "12");

        assertThat(PublicSpell.of(new Spell(ID, "SYN", null, Set.of(FREE), null, null, null, null, null, null, null,
                null), POLICY).orElseThrow()).returns(null, PublicSpell::difficultyLevel);
        assertThat(PublicMiracle.of(new Miracle(ID, "SYN", null, Set.of(FREE), null, null, null, dn, null, null, null,
                null), POLICY).orElseThrow()).returns("Hard", PublicMiracle::difficultyLevel)
                .returns("12", PublicMiracle::difficultyText);
        assertThat(PublicPower.of(new Power(ID, "SYN", null, Set.of(FREE), null, null, null, null, null, null, null,
                null, null, null), POLICY).orElseThrow()).returns(null, PublicPower::difficultyText);
    }

    @Test
    void publicationsAndTagsArePublicReferenceData() {
        var publication = new Publication(ID, BOOK, "SYN Sourcebook", 4711, "SYN Press", Set.of(2, 1));

        assertThat(PublicPublication.of(publication)).isEqualTo(new PublicPublication(ID, BOOK, BOOK, "SYN Sourcebook",
                "SYN Press", 4711, List.of(1, 2), "https://www.drivethrurpg.com/product/4711"));
        assertThat(PublicPublication.of(new Publication(ID, BOOK, "SYN", 0, null, null)).productIds()).isEmpty();
        assertThat(PublicTag.of(new Tag(ID, "SYN Tag", ClearanceLevel.ALPHA, MEMBER, null)))
                .isEqualTo(new PublicTag(ID, "syn-tag", "SYN Tag", MEMBER));
    }

    @Test
    void onlyAnEntryThatTheAnonymousReaderCannotReadHasATeaser() {
        var book = new Publication(MEMBER, BOOK, "SYN Sourcebook", 4711, null, Set.of(4711));
        Function<String, Optional<Publication>> publications = codexId -> BOOK.equals(codexId) ? Optional.of(book)
                : Optional.empty();
        var spell = (Spell) areas().filter(area -> "spell".equals(area.area())).findFirst().orElseThrow().entry()
                .apply(Set.of(BOOK, "sourcebook-unknown"), "SECRET");

        assertThat(PublicTeaser.of(spell, "spell", POLICY, publications)).contains(new PublicTeaser(ID, "SYN Spell",
                "spell", List.of(new PublicTeaser.Product(BOOK, "SYN Sourcebook",
                        "https://www.drivethrurpg.com/product/4711"),
                        new PublicTeaser.Product("sourcebook-unknown", null, null))));
        assertThat(PublicTeaser.of(new Spell(ID, "SYN", null, Set.of(FREE, BOOK), null, null, null, null, null, null,
                null, null), "spell", POLICY, publications)).isEmpty();
        assertThat(PublicTeaser.of(new Spell(ID, "SYN", null, Set.of(), null, null, null, null, null, null, null, null),
                "spell", POLICY, publications)).isEmpty();
    }
}
