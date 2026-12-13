/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Attributes;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.EmbeddedReferences;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.GalleryImage;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ImageGallery;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Prose;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ProseMap;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.DifficultyNumber;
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
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

/**
 * Exercises every column, attribute and detail-section extractor of every registered catalog descriptor
 * with richly populated entries and with sparse (null, blank, empty) entries.
 */
class CatalogCategoryRegistryCoverageTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID REF_1 = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID REF_2 = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000002");
    private static final Long MONEY = 1200L;
    private static final Integer INFLUENCE = 7;
    private static final int PRODUCT_ID = 123;
    private static final int TECH_AXIOM = 23;
    private static final int MAGIC_AXIOM = 9;
    private static final int SKILL_VALUE = 12;
    private static final int OTHER_SKILL_VALUE = 11;

    /**
     * Flattened rendering of one entry through one descriptor.
     *
     * @param columns  column key to text value
     * @param lists    column key to badge list
     * @param sections section kind/title (and attribute label) to extracted value
     */
    private record Rendered(Map<String, String> columns, Map<String, List<String>> lists, Map<String, Object> sections) {
    }

    private static <E extends CatalogEntry> Rendered render(final CatalogCategoryDescriptor<E> descriptor, final E entry) {
        Map<String, String> columns = new LinkedHashMap<>();
        Map<String, List<String>> lists = new LinkedHashMap<>();
        for (ColumnDescriptor<E> column : descriptor.columns()) {
            columns.put(column.key(), column.textExtractor().apply(entry));
            lists.put(column.key(), column.listExtractor().apply(entry));
        }
        Map<String, Object> sections = new LinkedHashMap<>();
        for (DetailSectionDescriptor<E> section : descriptor.detailSections()) {
            switch (section) {
                case Attributes<E> attributes -> attributes.fields().forEach(field ->
                        sections.put("attr:" + field.label() + (field.renderAsMarkup() ? ":markup" : ""),
                                field.valueExtractor().apply(entry)));
                case Prose<E> prose -> sections.put("prose:" + prose.title(), prose.rawMarkupExtractor().apply(entry));
                case ProseMap<E> map -> sections.put("proseMap:" + map.title(), map.rawMarkupMapExtractor().apply(entry));
                case EmbeddedReferences<E> refs -> sections.put("refs:" + refs.title() + ":" + refs.targetArea(),
                        refs.idsExtractor().apply(entry));
                case ImageGallery<E> gallery -> sections.put("gallery:" + gallery.title(),
                        gallery.imagesExtractor().apply(entry));
            }
        }
        return new Rendered(columns, lists, sections);
    }

    @Test
    void rejectsLookupOfAMissingArea() {
        assertThatThrownBy(() -> CatalogCategoryRegistry.forArea(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing descriptor for area: null");
    }

    @Test
    void listsDescriptorsInAreaDeclarationOrder() {
        assertThat(CatalogCategoryRegistry.all().stream().map(CatalogCategoryDescriptor::area).toList())
                .containsExactly(CatalogArea.values());
    }

    @Test
    void rejectsLookupWithMismatchingEntryClass() {
        assertThatThrownBy(() -> CatalogCategoryRegistry.forArea(CatalogArea.COSM, Race.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Area COSM expects " + Cosm.class + ", got " + Race.class);
    }

    @Test
    void rendersCosmColumnsAndSections() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.COSM, Cosm.class);
        Cosm rich = new Cosm(ID, "core-earth", "Core Earth", ClearanceLevel.ALPHA, Set.of("core"),
                Map.of("Tech", TECH_AXIOM, "Magic", MAGIC_AXIOM), "Our world.", "Law of Hope");

        Rendered r = render(descriptor, rich);

        assertThat(r.columns()).containsExactly(
                entry("name", "Core Earth"), entry("slug", "core-earth"),
                entry("clearance", "α"), entry("axioms", "Magic: 9, Tech: 23"));
        assertThat(r.lists()).containsEntry("clearance", List.of("alpha")).containsEntry("name", List.of());
        assertThat(r.sections()).containsExactly(
                entry("attr:Slug", "core-earth"), entry("attr:Axioms", "Magic: 9, Tech: 23"),
                entry("prose:Description", "Our world."), entry("prose:World Laws", "Law of Hope"));
        assertThat(descriptor.extractDirectGroupingKeys(rich, GroupingDimension.TAG)).isEmpty();

        Cosm sparse = new Cosm(ID, null, "Nowhere", null, null, null, null, null);
        Rendered s = render(descriptor, sparse);
        assertThat(s.columns()).containsEntry("slug", "").containsEntry("clearance", "").containsEntry("axioms", "");
        assertThat(s.lists()).containsEntry("clearance", List.of());
        assertThat(render(descriptor, new Cosm(ID, "x", "X", null, null, Map.of(), null, null)).columns())
                .containsEntry("axioms", "");
    }

    @Test
    void rendersRaceCategoryAndAttributeLimits() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.RACE, Race.class);
        Race major = new Race(ID, "Elf", ClearanceLevel.BETA, Set.of("aysle"), true,
                Map.of("Strength", SKILL_VALUE, "Dexterity", OTHER_SKILL_VALUE), "Infravision", "Fair folk", "Elf perks", null);
        Race minor = new Race(ID, "Gnome", null, Set.of("aysle"), false, null, null, null, null, null);

        Rendered m = render(descriptor, major);
        Rendered n = render(descriptor, minor);

        assertThat(m.columns()).containsEntry("major", "Yes").containsEntry("clearance", "β");
        assertThat(m.sections()).containsEntry("attr:Category", "Major Race")
                .containsEntry("attr:Attribute Limits", "Dexterity: 11, Strength: 12")
                .containsEntry("attr:Abilities:markup", "Infravision")
                .containsEntry("prose:Description", "Fair folk")
                .containsEntry("prose:Racial Perks", "Elf perks");
        assertThat(n.columns()).containsEntry("major", "");
        assertThat(n.sections()).containsEntry("attr:Category", "Minor Race").containsEntry("attr:Attribute Limits", "");
    }

    @Test
    void rendersPerkGroupBadgesCosmsAndDirectGroupings() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.PERK, Perk.class);
        Perk lowerCase = perk("prowess", true, Set.of("Core Earth", "aysle"));
        Perk hyphenated = perk("Combat-Perks", false, Set.of());
        Perk mixedCase = perk("  Mixed Case  ", false, null);
        Perk blank = perk("   ", false, null);
        Perk none = perk(null, false, null);

        Rendered r = render(descriptor, lowerCase);
        assertThat(r.columns()).containsEntry("group", "Prowess")
                .containsEntry("cosms", "aysle, core-earth")
                .containsEntry("contradiction", "Yes")
                .containsEntry("prerequisites", "Air vehicles");
        assertThat(r.lists()).containsEntry("cosms", List.of("aysle", "core-earth"));
        assertThat(r.sections()).containsEntry("attr:Group", "Prowess")
                .containsEntry("attr:Contradiction", "Yes")
                .containsEntry("attr:Prerequisites:markup", "Air vehicles")
                .containsEntry("prose:", "Soak damage");

        assertThat(render(descriptor, hyphenated).columns()).containsEntry("group", "Combat Perks")
                .containsEntry("contradiction", "").containsEntry("cosms", "");
        assertThat(render(descriptor, hyphenated).sections()).containsEntry("attr:Contradiction", "No");
        assertThat(render(descriptor, mixedCase).columns()).containsEntry("group", "Mixed Case");
        assertThat(render(descriptor, blank).columns()).containsEntry("group", "");
        assertThat(render(descriptor, none).sections()).containsEntry("attr:Group", "");

        assertThat(descriptor.extractDirectGroupingKeys(hyphenated, GroupingDimension.PERK_GROUP))
                .containsExactly("combat-perks");
        assertThat(descriptor.extractDirectGroupingKeys(lowerCase, GroupingDimension.RACE)).isEmpty();
        assertThat(descriptor.extractDirectGroupingKeys(none, GroupingDimension.PERK_GROUP)).isEmpty();
    }

    @Test
    void rendersPerkGroupProse() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.PERK_GROUP, PerkGroup.class);
        Rendered r = render(descriptor, new PerkGroup(ID, "Prowess", ClearanceLevel.GAMMA, Set.of("core"),
                "Group text", "Infos", null));
        assertThat(r.columns()).containsExactly(entry("name", "Prowess"), entry("clearance", "γ"));
        assertThat(r.sections()).containsExactly(entry("prose:", "Group text"),
                entry("prose:Additional Information", "Infos"));
    }

    @Test
    void rendersSpellStatisticsAndDifficultyNumberVariants() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.SPELL, Spell.class);
        Rendered r = render(descriptor, spell(new DifficultyNumber("12", " Target's Spirit "), Map.of("alteration", SKILL_VALUE)));
        assertThat(r.columns()).containsEntry("axiom", "12").containsEntry("dn", "12 Target's Spirit")
                .containsEntry("castingTime", "1 action").containsEntry("range", "10 m")
                .containsEntry("duration", "1 round");
        assertThat(r.sections()).containsEntry("attr:Magic Axiom", "12")
                .containsEntry("attr:Required Skills", "alteration: 12")
                .containsEntry("attr:Casting Time", "1 action")
                .containsEntry("attr:Difficulty Number", "12 Target's Spirit")
                .containsEntry("attr:Range", "10 m")
                .containsEntry("attr:Duration", "1 round")
                .containsEntry("prose:", "Fireball");

        assertThat(dn(descriptor, new DifficultyNumber(" 10 ", null))).isEqualTo("10");
        assertThat(dn(descriptor, new DifficultyNumber("  ", "Opposed"))).isEqualTo("Opposed");
        assertThat(dn(descriptor, new DifficultyNumber(null, "  "))).isEmpty();
        assertThat(dn(descriptor, null)).isEmpty();
        assertThat(render(descriptor, spell(null, null)).sections()).containsEntry("attr:Required Skills", "");
    }

    @Test
    void rendersSpellListUnlockingPerksCountAndReferences() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.SPELL_LIST, SpellList.class);
        Set<String> perks = new HashSet<>(Arrays.asList("spell-casting", null, "arcane-knowledge"));
        SpellList rich = new SpellList(ID, "Aysle Spells", ClearanceLevel.DELTA, Set.of("aysle"), Set.of("Aysle"),
                perks, List.of(REF_1, REF_2), "List text", "Notes", null, null);
        SpellList sparse = new SpellList(ID, "Empty", null, null, null, null, null, null, null, null, null);

        Rendered r = render(descriptor, rich);
        assertThat(r.columns()).containsEntry("clearance", "Δ").containsEntry("cosms", "aysle")
                .containsEntry("unlockingPerks", "Arcane Knowledge, Spell Casting").containsEntry("count", "2");
        assertThat(r.sections()).containsEntry("attr:Unlocking Perks", "Arcane Knowledge, Spell Casting")
                .containsEntry("prose:", "List text").containsEntry("prose:Notes", "Notes")
                .containsEntry("refs:Spells:SPELL", List.of(REF_1, REF_2));

        Rendered s = render(descriptor, sparse);
        assertThat(s.columns()).containsEntry("unlockingPerks", "").containsEntry("count", "0").containsEntry("cosms", "");
        assertThat(s.sections()).containsEntry("refs:Spells:SPELL", List.of());
        assertThat(render(descriptor, rich.withReferencedEntries(List.of())).columns()).containsEntry("count", "0");
        SpellList emptyPerks = new SpellList(ID, "E", null, null, null, Set.of(), null, null, null, null, null);
        assertThat(render(descriptor, emptyPerks).sections()).containsEntry("attr:Unlocking Perks", "");
    }

    @Test
    void rendersMiracleStatistics() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.MIRACLE, Miracle.class);
        Miracle miracle = new Miracle(ID, "Bless", ClearanceLevel.OMEGA, Set.of("core"), "14",
                Map.of("faith", SKILL_VALUE), "1 minute", new DifficultyNumber("10", null), "touch", "1 hour",
                "Blessing", null);
        Rendered r = render(descriptor, miracle);
        assertThat(r.columns()).containsEntry("clearance", "Ω").containsEntry("axiom", "14").containsEntry("dn", "10")
                .containsEntry("castingTime", "1 minute").containsEntry("range", "touch")
                .containsEntry("duration", "1 hour");
        assertThat(r.sections()).containsEntry("attr:Spirit Axiom", "14")
                .containsEntry("attr:Required Skills", "faith: 12")
                .containsEntry("attr:Difficulty Number", "10")
                .containsEntry("prose:", "Blessing");
    }

    @Test
    void rendersMiracleList() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.MIRACLE_LIST, MiracleList.class);
        MiracleList rich = new MiracleList(ID, "Dunad", null, Set.of("aysle"), Set.of("aysle"),
                Set.of("faith-dunad"), List.of(REF_1), "Text", "Notes", null, null);
        MiracleList sparse = new MiracleList(ID, "Empty", null, null, null, null, null, null, null, null, null);
        Rendered r = render(descriptor, rich);
        assertThat(r.columns()).containsEntry("unlockingPerks", "Faith Dunad").containsEntry("count", "1")
                .containsEntry("cosms", "aysle");
        assertThat(r.sections()).containsEntry("attr:Unlocking Perks", "Faith Dunad")
                .containsEntry("prose:", "Text").containsEntry("prose:Notes", "Notes")
                .containsEntry("refs:Miracles:MIRACLE", List.of(REF_1));
        assertThat(render(descriptor, sparse).columns()).containsEntry("count", "0").containsEntry("unlockingPerks", "");
        assertThat(render(descriptor, sparse).sections()).containsEntry("attr:Unlocking Perks", "");
    }

    @Test
    void rendersPowerStatistics() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.POWER, Power.class);
        Power power = new Power(ID, "Telekinesis", null, Set.of("core"), "Psionic",
                Map.of("kinesis", SKILL_VALUE), "1 action", new DifficultyNumber(null, "Weight"), "10 m",
                "Concentration", "Move things", "Range", "Fatigue", null);
        Rendered r = render(descriptor, power);
        assertThat(r.columns()).containsEntry("axiom", "Psionic").containsEntry("dn", "Weight")
                .containsEntry("castingTime", "1 action").containsEntry("range", "10 m")
                .containsEntry("duration", "Concentration");
        assertThat(r.sections()).containsEntry("attr:Axiom", "Psionic")
                .containsEntry("attr:Required Skills", "kinesis: 12")
                .containsEntry("attr:Activation Time", "1 action")
                .containsEntry("attr:Difficulty Number", "Weight")
                .containsEntry("attr:Range", "10 m")
                .containsEntry("attr:Duration", "Concentration")
                .containsEntry("prose:", "Move things")
                .containsEntry("prose:Enhancements", "Range")
                .containsEntry("prose:Limitations", "Fatigue");
    }

    @Test
    void rendersPowerList() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.POWER_LIST, PowerList.class);
        PowerList rich = new PowerList(ID, "Psionics", null, Set.of("core"), Set.of("core-earth"),
                Set.of("psionic-talent"), List.of(REF_1, REF_2), "Text", "Notes", null, null);
        PowerList sparse = new PowerList(ID, "Empty", null, null, null, null, null, null, null, null, null);
        Rendered r = render(descriptor, rich);
        assertThat(r.columns()).containsEntry("unlockingPerks", "Psionic Talent").containsEntry("count", "2")
                .containsEntry("cosms", "core-earth");
        assertThat(r.sections()).containsEntry("attr:Unlocking Perks", "Psionic Talent")
                .containsEntry("prose:", "Text").containsEntry("prose:Notes", "Notes")
                .containsEntry("refs:Powers:POWER", List.of(REF_1, REF_2));
        assertThat(render(descriptor, sparse).columns()).containsEntry("count", "0").containsEntry("unlockingPerks", "");
        assertThat(render(descriptor, sparse).sections()).containsEntry("attr:Unlocking Perks", "");
    }

    @Test
    void rendersItemAxiomsPriceTypeAndGrouping() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.ITEM, Item.class);
        Item both = item("melee-weapons", " 24 ", " 12 ");
        Rendered r = render(descriptor, both);
        assertThat(r.columns()).containsEntry("type", "Melee Weapons").containsEntry("axiom", "T24, M12")
                .containsEntry("price", "1200 (7)").containsEntry("bonus", "+3").containsEntry("cosms", "tharkold");
        assertThat(r.sections()).containsEntry("attr:Type", "Melee Weapons")
                .containsEntry("attr:Tech Axiom", " 24 ")
                .containsEntry("attr:Magic Axiom", " 12 ")
                .containsEntry("attr:Price", "1200 (7)")
                .containsEntry("attr:Damage / Bonus", "+3")
                .containsEntry("attr:Ammo", "Cell")
                .containsEntry("attr:Range", "20/40/80")
                .containsEntry("attr:Features:markup", "Beam")
                .containsEntry("prose:Additional Features", "Extra")
                .containsEntry("prose:", "Text");

        assertThat(axiom(descriptor, item(null, null, null))).isEmpty();
        assertThat(axiom(descriptor, item(null, "  ", "  "))).isEmpty();
        assertThat(axiom(descriptor, item(null, null, "12"))).isEqualTo("M12");
        assertThat(axiom(descriptor, item(null, "  ", "12"))).isEqualTo("M12");
        assertThat(axiom(descriptor, item(null, "24", null))).isEqualTo("T24");

        assertThat(descriptor.extractDirectGroupingKeys(both, GroupingDimension.ITEM_TYPE)).containsExactly("melee-weapons");
        assertThat(descriptor.extractDirectGroupingKeys(both, GroupingDimension.VEHICLE_TYPE)).isEmpty();
    }

    @Test
    void rendersVehicleStatisticsWeaponryAndGrouping() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.VEHICLE, Vehicle.class);
        List<VehicleWeapon> weaponry = new ArrayList<>(Arrays.asList(
                new VehicleWeapon(REF_1, "100", "2"), null, new VehicleWeapon(null, "50", "1"),
                new VehicleWeapon(REF_2, null, null)));
        Vehicle rich = vehicle("ground", true, " 50 ", " +2 ", weaponry);

        Rendered r = render(descriptor, rich);
        assertThat(r.columns()).containsEntry("type", "Ground").containsEntry("axiomTech", "21")
                .containsEntry("speed", "100 kph").containsEntry("tough", "15").containsEntry("price", "1200 (7)")
                .containsEntry("cosms", "core-earth");
        assertThat(r.sections()).containsEntry("attr:Type", "Ground")
                .containsEntry("attr:Unique", "Yes")
                .containsEntry("attr:Tech Axiom", "21")
                .containsEntry("attr:Top Speed", "100 kph")
                .containsEntry("attr:Speed Value / Mod", "50 / +2")
                .containsEntry("attr:Size", "Large")
                .containsEntry("attr:Passengers", "4")
                .containsEntry("attr:Maneuver Rating", "-1")
                .containsEntry("attr:Toughness", "15")
                .containsEntry("attr:Wounds", "3")
                .containsEntry("attr:Price", "1200 (7)")
                .containsEntry("prose:", "Text")
                .containsEntry("refs:Mounted Weaponry:ITEM", List.of(REF_1, REF_2));

        Rendered s = render(descriptor, vehicle(null, false, null, "+1", null));
        assertThat(s.sections()).containsEntry("attr:Unique", "")
                .containsEntry("attr:Speed Value / Mod", "+1")
                .containsEntry("refs:Mounted Weaponry:ITEM", List.of());
        assertThat(render(descriptor, vehicle(null, false, null, null, List.of())).sections())
                .containsEntry("refs:Mounted Weaponry:ITEM", List.of())
                .containsEntry("attr:Speed Value / Mod", "");

        assertThat(descriptor.extractDirectGroupingKeys(rich, GroupingDimension.VEHICLE_TYPE)).containsExactly("ground");
        assertThat(descriptor.extractDirectGroupingKeys(rich, GroupingDimension.ITEM_TYPE)).isEmpty();
    }

    @Test
    void rendersShardAttributes() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.SHARD, Shard.class);
        Shard shard = new Shard(ID, "Heart", null, Set.of("core"), Set.of("aysle"), "10", "15", "Guard",
                "Text", "Powers", "Restrictions", null);
        Rendered r = render(descriptor, shard);
        assertThat(r.columns()).containsEntry("possibilities", "10").containsEntry("tappingDifficulty", "15")
                .containsEntry("cosms", "aysle");
        assertThat(r.sections()).containsEntry("attr:Possibilities", "10")
                .containsEntry("attr:Tapping Difficulty", "15")
                .containsEntry("attr:Purpose:markup", "Guard")
                .containsEntry("prose:", "Text")
                .containsEntry("prose:Powers", "Powers")
                .containsEntry("prose:Restrictions", "Restrictions");
    }

    @Test
    void rendersThreatAttributesMovementSkillsAndLists() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.THREAT, Threat.class);
        Threat rich = threat(true, new String[] {"8", null, "  ", " 9 ", "10"}, new String[] {"10", null, " 5 "},
                Map.of("fire combat", "12", "dodge", "10"),
                new ArrayList<>(Arrays.asList("Dirty Fighter", null, "  ", "Fast")), List.of("Rifle"));

        Rendered r = render(descriptor, rich);
        assertThat(r.columns()).containsEntry("unique", "Yes").containsEntry("tough", "12").containsEntry("wounds", "3")
                .containsEntry("cosms", "orrorsh");
        assertThat(r.sections()).containsEntry("attr:Subtitle", "Sub")
                .containsEntry("attr:Unique", "Yes")
                .containsEntry("attr:Attributes", "CHA 8 | DEX – | MIN – | SPI 9 | STR 10")
                .containsEntry("attr:Movement", "Walk 10 | Swim 5")
                .containsEntry("attr:Toughness", "12")
                .containsEntry("attr:Shock", "8")
                .containsEntry("attr:Wounds", "3")
                .containsEntry("attr:Possibilities", "2")
                .containsEntry("attr:Skills", "dodge 10, fire combat 12")
                .containsEntry("attr:Perks:markup", "Dirty Fighter, Fast")
                .containsEntry("attr:Equipment:markup", "Rifle")
                .containsEntry("prose:Quote", "Grr")
                .containsEntry("prose:", "Text")
                .containsEntry("proseMap:Special Abilities", Map.of("Bite", "STR+2"));

        Threat sparse = threat(false, new String[5], new String[] {"  ", " 20 ", "5"}, null, null, List.of());
        Rendered s = render(descriptor, sparse);
        assertThat(s.columns()).containsEntry("unique", "");
        assertThat(s.sections()).containsEntry("attr:Unique", "")
                .containsEntry("attr:Attributes", "CHA – | DEX – | MIN – | SPI – | STR –")
                .containsEntry("attr:Movement", "Fly 20 | Swim 5")
                .containsEntry("attr:Skills", "")
                .containsEntry("attr:Perks:markup", "")
                .containsEntry("attr:Equipment:markup", "");
        assertThat(render(descriptor, threat(false, new String[5], new String[3], Map.of(), null, null)).sections())
                .containsEntry("attr:Movement", "")
                .containsEntry("attr:Skills", "");
    }

    @Test
    void rendersPublicationPublisherProductIdAndStoreLink() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.PUBLICATION, Publication.class);
        Publication official = new Publication(ID, "core-rulebook", "Core Rules", PRODUCT_ID, null, Set.of());
        Publication blankParty = new Publication(ID, "x", "X", 0, "  ", Set.of());
        Publication thirdParty = new Publication(ID, "y", "Y", 0, "Infiniverse", Set.of());

        Rendered r = render(descriptor, official);
        assertThat(r.columns()).containsExactly(entry("name", "Core Rules"), entry("codexId", "core-rulebook"),
                entry("thirdParty", "Ulisses Spiele"), entry("store", "https://www.drivethrurpg.com/product/123"));
        assertThat(r.sections()).containsExactly(entry("attr:Codex ID", "core-rulebook"),
                entry("attr:Publisher / Line", "Ulisses Spiele"), entry("attr:Primary Product ID", "123"),
                entry("attr:DriveThruRPG Store", "https://www.drivethrurpg.com/product/123"));

        Rendered b = render(descriptor, blankParty);
        assertThat(b.columns()).containsEntry("thirdParty", "Ulisses Spiele").containsEntry("store", "");
        assertThat(b.sections()).containsEntry("attr:Publisher / Line", "Ulisses Spiele")
                .containsEntry("attr:Primary Product ID", "");

        Rendered t = render(descriptor, thirdParty);
        assertThat(t.columns()).containsEntry("thirdParty", "Infiniverse");
        assertThat(t.sections()).containsEntry("attr:Publisher / Line", "Infiniverse");
        assertThat(descriptor.facets()).isEmpty();
    }

    @Test
    void rendersArticleAndTagParentReferences() {
        var articles = CatalogCategoryRegistry.forArea(CatalogArea.ARTICLE, Article.class);
        Rendered a = render(articles, new Article(ID, "Errata", ClearanceLevel.ALPHA, "Fixes", null));
        assertThat(a.columns()).containsExactly(entry("name", "Errata"), entry("clearance", "α"));
        assertThat(a.sections()).containsExactly(entry("prose:", "Fixes"));

        var tags = CatalogCategoryRegistry.forArea(CatalogArea.TAG, Tag.class);
        Rendered child = render(tags, new Tag(ID, "Child", null, REF_1, null));
        Rendered root = render(tags, new Tag(ID, "Root", ClearanceLevel.BETA, null, null));
        assertThat(child.columns()).containsEntry("hasParent", "Yes").containsEntry("clearance", "");
        assertThat(child.sections()).containsEntry("refs:Parent Tag:TAG", List.of(REF_1));
        assertThat(root.columns()).containsEntry("hasParent", "").containsEntry("clearance", "β");
        assertThat(root.sections()).containsEntry("refs:Parent Tag:TAG", List.of());
    }

    @Test
    void rendersDeckDownloadsBackImageAndGallery() {
        var descriptor = CatalogCategoryRegistry.forArea(CatalogArea.DECK, Deck.class);
        Deck deck = new Deck(ID, "aysle-cosm", "Aysle Cosm Deck", DeckType.COSM, "aysle", "Aysle", 1, List.of(
                new DeckCard("AY-01", "aysle-sourcebook", 1),
                new DeckCard("CR-02", "core-rulebook", 2)));

        Rendered r = render(descriptor, deck);
        assertThat(r.columns()).containsExactly(
                entry("name", "Aysle Cosm Deck"),
                entry("type", "Cosm Deck"),
                entry("cosms", "aysle"),
                entry("cards", "2"),
                entry("zipWebp", "/decks/aysle-cosm/cards-webp.zip"),
                entry("zipJpg", "/decks/aysle-cosm/cards-jpg.zip"),
                entry("sdf", "/decks/aysle-cosm/foundry-sdf.zip"),
                entry("back", "/gated/aysle-sourcebook/decks/aysle-cosm/back.webp"));
        assertThat(r.lists()).containsEntry("cosms", List.of("aysle"));
        assertThat(r.sections()).containsEntry("attr:Type", "Cosm Deck")
                .containsEntry("attr:Cards", "2")
                .containsEntry("attr:Source Publications", "Aysle Sourcebook, Core Rulebook")
                .containsEntry("gallery:Cards", List.of(
                        new GalleryImage("/gated/aysle-sourcebook/decks/aysle-cosm/ay-01.webp", "AY-01", "aysle-sourcebook"),
                        new GalleryImage("/gated/core-rulebook/decks/aysle-cosm/cr-02.webp", "CR-02", "core-rulebook")));

        Rendered empty = render(descriptor, deck.withCards(List.of()));
        assertThat(empty.columns()).containsEntry("back", "").containsEntry("cards", "0");
        assertThat(empty.sections()).containsEntry("attr:Source Publications", "").containsEntry("gallery:Cards", List.of());
    }

    private static String dn(final CatalogCategoryDescriptor<Spell> descriptor, final DifficultyNumber dn) {
        return render(descriptor, spell(dn, null)).columns().get("dn");
    }

    private static String axiom(final CatalogCategoryDescriptor<Item> descriptor, final Item item) {
        return render(descriptor, item).columns().get("axiom");
    }

    private static Perk perk(final String group, final boolean contradiction, final Set<String> cosms) {
        return new Perk(ID, "Ace Pilot", ClearanceLevel.BETA, Set.of("core"), contradiction, cosms, group,
                "Air vehicles", "Soak damage", null);
    }

    private static Spell spell(final DifficultyNumber dn, final Map<String, Integer> skills) {
        return new Spell(ID, "Fireball", ClearanceLevel.BETA, Set.of("core"), "12", skills, "1 action", dn,
                "10 m", "1 round", "Fireball", null);
    }

    private static Item item(final String type, final String tech, final String magic) {
        return new Item(ID, "Laser", null, Set.of("core"), type, Set.of("tharkold"), tech, magic, MONEY, INFLUENCE,
                "+3", "Cell", "20/40/80", "Beam", "Extra", "Text", null);
    }

    private static Vehicle vehicle(final String type, final boolean unique, final String speedValue,
                                   final String speedMod, final List<VehicleWeapon> weaponry) {
        return new Vehicle(ID, "Jeep", null, Set.of("core"), type, Set.of("core-earth"), "21", unique, "100 kph",
                speedValue, speedMod, "Large", "4", "-1", "3", "15", MONEY, INFLUENCE, weaponry, "Text", null);
    }

    private static Threat threat(final boolean unique, final String[] attributes, final String[] moves,
                                 final Map<String, String> skills, final List<String> perks,
                                 final List<String> equipment) {
        return new Threat(ID, "Ghoul", null, Set.of("core"), Set.of("orrorsh"), unique, "Sub", "Grr", "Text",
                attributes[0], attributes[1], attributes[2], attributes[3], attributes[4], skills,
                moves[0], moves[1], moves[2], "12", "8", "3", equipment, perks, "2", Map.of("Bite", "STR+2"), null);
    }
}
