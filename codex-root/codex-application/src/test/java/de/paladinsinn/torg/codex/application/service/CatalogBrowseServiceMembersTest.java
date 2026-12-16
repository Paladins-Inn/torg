/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.SortDirection;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.AreaSource;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.memory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * The members of one list ({@code browseMembers}): only granted members of a granted list, read through the restricted
 * queries without usage, with the list fixed and the facet options taken from the members only.
 */
class CatalogBrowseServiceMembersTest {

    private static final String CORE = OwnedProducts.FREE_TIER;
    private static final String AYSLE = "sourcebook-aysle";

    private final CatalogUsageObserver usage = mock(CatalogUsageObserver.class);
    private final CatalogAccessPolicy policy = new CatalogAccessPolicy();
    /** The ownership of the caller; tests switch it to compare two ownership states. */
    private OwnedProducts owned = OwnedProducts.anonymous();
    private final CallerProductsPort caller = () -> owned;

    private final Spell zap = spell("Zap", ClearanceLevel.ALPHA, CORE);
    private final Spell arcaneBolt = spell("Arcane Bolt", ClearanceLevel.BETA, CORE);
    private final Spell hiddenFire = spell("Hidden Fire", ClearanceLevel.ALPHA, AYSLE);
    private final Spell outsider = spell("Outsider", ClearanceLevel.GAMMA, CORE);
    private final SpellList cantrips = spellList("Cantrips", CORE, zap, arcaneBolt, hiddenFire);
    private final SpellList aysleLore = spellList("Aysle Lore", AYSLE, hiddenFire);
    private final SpellList shared = spellList("Shared", CORE, zap, outsider);
    private final Tag magic = new Tag(id("tag:magic"), "Magic", null, null, null);
    private final Tag unused = new Tag(id("tag:unused"), "Unused", null, null, null);
    private final Publication aysleBook = new Publication(id("publication:aysle"), AYSLE, "Aysle", 0, null, Set.of());
    /** Tag assignments like the persistence adapter: only those of the requested entries. */
    private final EntryTagPort tags = (area, entries) -> Map.of(
                    zap.id(), Set.of(magic.id()), outsider.id(), Set.of(unused.id())).entrySet().stream()
            .filter(assignment -> entries.contains(assignment.getKey()))
            .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

    private <T extends ProductBoundEntry> AreaSource restricted(
            final CatalogArea area, final EntityType type, final List<T> records) {
        return AreaSource.restricted(area, new RestrictedCatalogQueryService<>(
                type, memory(records), caller, (a, i, n) -> { }, policy, usage));
    }

    private CatalogBrowseService spells() {
        return new CatalogBrowseService(List.of(
                restricted(CatalogArea.SPELL, EntityType.SPELL, List.of(zap, arcaneBolt, hiddenFire, outsider)),
                restricted(CatalogArea.SPELL_LIST, EntityType.SPELL_LIST, List.of(cantrips, aysleLore, shared)),
                AreaSource.tags(new CatalogQueryService<>(CatalogArea.TAG, memory(List.of(magic, unused)), usage)),
                AreaSource.publications(new CatalogQueryService<>(
                        CatalogArea.PUBLICATION, memory(List.of(aysleBook)), usage))),
                usage, CatalogBrowseService.NO_DECKS, tags);
    }

    private static Spell spell(final String name, final ClearanceLevel clearance, final String product) {
        return new Spell(id("spell:" + name), name, clearance, Set.of(product), null, Map.of(), null, null, null,
                null, null, null);
    }

    private static SpellList spellList(final String name, final String product, final Spell... spells) {
        return new SpellList(id("list:" + name), name, null, Set.of(product), Set.of(), Set.of(),
                List.of(spells).stream().map(Spell::id).toList(), null, null, null, null);
    }

    private static CatalogFilterCriteria criteria(
            final String query, final Map<GroupingDimension, Set<String>> groupings) {
        return new CatalogFilterCriteria(query, Set.of(), groupings, "name", SortDirection.ASC);
    }

    private static List<String> names(final CatalogBrowseResult result) {
        return result.entries().stream().map(ResolvedEntry::entry).map(CatalogEntry::name).toList();
    }

    private static List<String> keys(final List<FacetOption> options) {
        return options.stream().map(FacetOption::key).toList();
    }

    @Test
    void membersOfASpellListAreItsReadableSpellsSortedByName() {
        CatalogBrowseResult result = spells().browseMembers(CatalogArea.SPELL_LIST, "cantrips", null).orElseThrow();

        assertThat(result.area()).isEqualTo(CatalogArea.SPELL);
        assertThat(names(result)).containsExactly("Arcane Bolt", "Zap");
        assertThat(result.entries()).extracting(ResolvedEntry::canonicalSlug).containsExactly("arcane-bolt", "zap");
        assertThat(result.totalAccessibleInCategory()).isEqualTo(2);
        assertThat(result.appliedCriteria()).isEqualTo(CatalogFilterCriteria.empty());
    }

    @Test
    void anOwnerOfTheGatedProductSeesTheGatedMemberAndTheGatedList() {
        CatalogBrowseService service = spells();
        CatalogBrowseResult anonymous = service.browseMembers(
                CatalogArea.SPELL_LIST, "cantrips", CatalogFilterCriteria.empty()).orElseThrow();
        Optional<CatalogBrowseResult> anonymousLore = service.browseMembers(
                CatalogArea.SPELL_LIST, "aysle-lore", CatalogFilterCriteria.empty());

        owned = OwnedProducts.of(Set.of(AYSLE));
        CatalogBrowseResult owner = service.browseMembers(
                CatalogArea.SPELL_LIST, "cantrips", CatalogFilterCriteria.empty()).orElseThrow();
        Optional<CatalogBrowseResult> ownerLore = service.browseMembers(
                CatalogArea.SPELL_LIST, "aysle-lore", CatalogFilterCriteria.empty());

        assertThat(names(anonymous)).containsExactly("Arcane Bolt", "Zap");
        assertThat(anonymous.totalAccessibleInCategory()).isEqualTo(2);
        assertThat(names(owner)).containsExactly("Arcane Bolt", "Hidden Fire", "Zap");
        assertThat(owner.totalAccessibleInCategory()).isEqualTo(3);
        assertThat(anonymousLore).isEmpty();
        assertThat(ownerLore).hasValueSatisfying(lore -> assertThat(names(lore)).containsExactly("Hidden Fire"));
    }

    @Test
    void anUnknownListHasNoMembers() {
        CatalogBrowseService service = spells();

        assertThat(service.browseMembers(CatalogArea.SPELL_LIST, "no-such-list", null)).isEmpty();
        assertThat(service.browseMembers(CatalogArea.SPELL_LIST, id("list:unknown").toString(), null)).isEmpty();
        assertThat(service.browseMembers(CatalogArea.SPELL_LIST, null, null)).isEmpty();
        assertThat(service.browseMembers(CatalogArea.SPELL_LIST, "", null)).isEmpty();
    }

    @Test
    void theListIsFoundByItsUuidAndByAnUnnormalisedSlug() {
        CatalogBrowseService service = spells();

        assertThat(service.browseMembers(CatalogArea.SPELL_LIST, cantrips.id().toString(), null))
                .hasValueSatisfying(result -> assertThat(names(result)).containsExactly("Arcane Bolt", "Zap"));
        assertThat(service.browseMembers(CatalogArea.SPELL_LIST, "  Cantrips ", null))
                .hasValueSatisfying(result -> assertThat(names(result)).containsExactly("Arcane Bolt", "Zap"));
    }

    @Test
    void anAreaWithoutMemberAreaIsRejected() {
        CatalogBrowseService service = spells();

        assertThatThrownBy(() -> service.browseMembers(CatalogArea.SPELL, "zap", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Catalog area SPELL has no member area");
        assertThatThrownBy(() -> service.browseMembers(CatalogArea.TAG, "magic", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Catalog area TAG has no member area");
    }

    @Test
    void aListInTheCriteriaCannotChangeOrWidenTheList() {
        CatalogFilterCriteria other = criteria("", Map.of(
                GroupingDimension.SPELL_LIST, Set.of("shared", "aysle-lore"),
                GroupingDimension.CLEARANCE, Set.of("alpha")));

        CatalogBrowseResult result = spells().browseMembers(CatalogArea.SPELL_LIST, "cantrips", other).orElseThrow();

        assertThat(names(result)).containsExactly("Zap");
        assertThat(result.totalAccessibleInCategory()).isEqualTo(2);
        assertThat(result.appliedCriteria().groupings())
                .isEqualTo(Map.of(GroupingDimension.CLEARANCE, Set.of("alpha")));
        assertThat(result.availableFacets()).containsOnlyKeys(GroupingDimension.CLEARANCE);
    }

    @Test
    void theTotalCountsTheReadableMembersBeforeSearchFacetsAndTags() {
        CatalogBrowseResult result = spells().browseMembers(CatalogArea.SPELL_LIST, "cantrips",
                criteria("bolt", Map.of())).orElseThrow();

        assertThat(names(result)).containsExactly("Arcane Bolt");
        assertThat(result.totalAccessibleInCategory()).isEqualTo(2);
    }

    @Test
    void facetAndTagOptionsComeOnlyFromTheMembers() {
        CatalogBrowseService service = spells();
        CatalogBrowseResult members = service.browseMembers(CatalogArea.SPELL_LIST, "cantrips", null).orElseThrow();
        CatalogBrowseResult area = service.browse(CatalogArea.SPELL, null);

        assertThat(keys(members.availableFacets().get(GroupingDimension.CLEARANCE))).containsExactly("alpha", "beta");
        assertThat(keys(area.availableFacets().get(GroupingDimension.CLEARANCE)))
                .containsExactly("alpha", "beta", "gamma", "delta", "omega");
        assertThat(keys(members.availableTags())).containsExactly("magic");
        assertThat(keys(area.availableTags())).containsExactly("magic", "unused");
        assertThat(members.availableCosms()).isEmpty();
    }

    @Test
    void thePublicationFilterAppliesToTheMembers() {
        owned = OwnedProducts.of(Set.of(AYSLE));
        CatalogFilterCriteria byAysle = new CatalogFilterCriteria("", Set.of(), Map.of(), "name", SortDirection.ASC,
                new PublicationFilter.ByUuid(aysleBook.id()));

        CatalogBrowseResult result = spells().browseMembers(CatalogArea.SPELL_LIST, "cantrips", byAysle)
                .orElseThrow();

        assertThat(names(result)).containsExactly("Hidden Fire");
        assertThat(result.totalAccessibleInCategory()).isEqualTo(1);
    }

    @Test
    void browsingMembersRecordsNoUsageWhileBrowsingTheAreaStillDoes() {
        CatalogBrowseService service = spells();
        CatalogFilterCriteria filtered = criteria("", Map.of(GroupingDimension.SPELL_LIST, Set.of("cantrips")));

        service.browseMembers(CatalogArea.SPELL_LIST, "cantrips", filtered).orElseThrow();
        service.browseMembers(CatalogArea.SPELL_LIST, "no-such-list", filtered);
        verifyNoInteractions(usage);

        service.browse(CatalogArea.SPELL, filtered);
        verify(usage).categoryAccessed(CatalogArea.SPELL);
        verify(usage).groupingAccessed(GroupingDimension.SPELL_LIST, "cantrips");
        verifyNoMoreInteractions(usage);
    }

    @Test
    void miracleAndPowerListsListTheirMembers() {
        Miracle heal = new Miracle(id("miracle:Heal"), "Heal", null, Set.of(CORE), null, Map.of(), null, null, null,
                null, null, null);
        Miracle smite = new Miracle(id("miracle:Smite"), "Smite", null, Set.of(CORE), null, Map.of(), null, null,
                null, null, null, null);
        MiracleList faith = new MiracleList(id("list:Faith"), "Faith", null, Set.of(CORE), Set.of(), Set.of(),
                List.of(smite.id()), null, null, null, null);
        Power blink = new Power(id("power:Blink"), "Blink", null, Set.of(CORE), null, Map.of(), null, null, null,
                null, null, null, null, null);
        Power lift = new Power(id("power:Lift"), "Lift", null, Set.of(CORE), null, Map.of(), null, null, null,
                null, null, null, null, null);
        PowerList mind = new PowerList(id("list:Mind"), "Mind", null, Set.of(CORE), Set.of(), Set.of(),
                List.of(lift.id()), null, null, null, null);
        CatalogBrowseService service = new CatalogBrowseService(List.of(
                restricted(CatalogArea.MIRACLE, EntityType.MIRACLE, List.of(heal, smite)),
                restricted(CatalogArea.MIRACLE_LIST, EntityType.MIRACLE_LIST, List.of(faith)),
                restricted(CatalogArea.POWER, EntityType.POWER, List.of(blink, lift)),
                restricted(CatalogArea.POWER_LIST, EntityType.POWER_LIST, List.of(mind))), usage);

        assertThat(service.browseMembers(CatalogArea.MIRACLE_LIST, "faith", null)).hasValueSatisfying(result -> {
            assertThat(result.area()).isEqualTo(CatalogArea.MIRACLE);
            assertThat(names(result)).containsExactly("Smite");
        });
        assertThat(service.browseMembers(CatalogArea.POWER_LIST, "mind", null)).hasValueSatisfying(result -> {
            assertThat(result.area()).isEqualTo(CatalogArea.POWER);
            assertThat(names(result)).containsExactly("Lift");
        });
        verifyNoInteractions(usage);
    }

    @Test
    void perkGroupsSharingASlugMatchTheirPerksByTheNormalisedGroupSlug() {
        PerkGroup combat = new PerkGroup(UUID.fromString("00000000-0000-4000-8000-000000000001"), "Combat", null,
                Set.of(CORE), null, null, null);
        PerkGroup combatAgain = new PerkGroup(UUID.fromString("ffffffff-0000-4000-8000-000000000002"), "Combat", null,
                Set.of(CORE), null, null, null);
        Perk brawler = perk("Brawler", ClearanceLevel.ALPHA, " Combat ", Set.of("aysle"), "Elf");
        Perk archer = perk("Archer", ClearanceLevel.BETA, "combat", Set.of(), "");
        Perk dancer = perk("Dancer", ClearanceLevel.GAMMA, "Social", Set.of("tharkold"), "Dwarf");
        Cosm aysleCosm = new Cosm(id("cosm:aysle"), "aysle", "Aysle", null, Set.of(CORE), Map.of(), "", "");
        Cosm tharkold = new Cosm(id("cosm:tharkold"), "tharkold", "Tharkold", null, Set.of(CORE), Map.of(), "", "");
        Race elf = new Race(id("race:Elf"), "Elf", null, Set.of(CORE), true, Map.of(), "", "", "", null);
        Race dwarf = new Race(id("race:Dwarf"), "Dwarf", null, Set.of(CORE), true, Map.of(), "", "", "", null);
        CatalogBrowseService service = new CatalogBrowseService(List.of(
                restricted(CatalogArea.PERK, EntityType.PERK, List.of(brawler, archer, dancer)),
                restricted(CatalogArea.PERK_GROUP, EntityType.GROUP, List.of(combat, combatAgain)),
                restricted(CatalogArea.COSM, EntityType.COSM, List.of(aysleCosm, tharkold)),
                restricted(CatalogArea.RACE, EntityType.RACE, List.of(elf, dwarf))), usage);

        CatalogBrowseResult first = service.browseMembers(CatalogArea.PERK_GROUP, "combat", null).orElseThrow();
        CatalogBrowseResult second = service.browseMembers(
                CatalogArea.PERK_GROUP, "combat-ffffffff", null).orElseThrow();
        CatalogBrowseResult byId = service.browseMembers(
                CatalogArea.PERK_GROUP, combatAgain.id().toString(), null).orElseThrow();

        assertThat(first.area()).isEqualTo(CatalogArea.PERK);
        assertThat(names(first)).containsExactly("Archer", "Brawler");
        assertThat(names(second)).containsExactly("Archer", "Brawler");
        assertThat(names(byId)).containsExactly("Archer", "Brawler");
        assertThat(keys(first.availableCosms())).containsExactly("aysle");
        assertThat(first.availableFacets()).containsOnlyKeys(GroupingDimension.CLEARANCE, GroupingDimension.RACE);
        assertThat(keys(first.availableFacets().get(GroupingDimension.RACE))).containsExactly("elf");
        assertThat(keys(first.availableFacets().get(GroupingDimension.CLEARANCE))).containsExactly("alpha", "beta");
        assertThat(service.browseMembers(CatalogArea.PERK_GROUP, "social", null)).isEmpty();
        verifyNoInteractions(usage);
    }

    private static Perk perk(final String name, final ClearanceLevel clearance, final String group,
                             final Set<String> cosms, final String prerequisites) {
        return new Perk(id("perk:" + name), name, clearance, Set.of(CORE), false, cosms, group, prerequisites, null,
                null);
    }
}
