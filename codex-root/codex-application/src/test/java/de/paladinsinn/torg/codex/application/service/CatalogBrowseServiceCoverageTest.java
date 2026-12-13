/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.PublicationSelection;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.PublicationContentCount;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.SortDirection;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.AreaSource;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.RawLookupResult;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.perk;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.publication;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.source;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spellList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Uniform browse and detail behavior over less common source shapes: decks, missing sources, records without slug,
 * name or codex ID, list, race and type facets, natural sorting and embedded references.
 */
class CatalogBrowseServiceCoverageTest {

    private static final String AYSLE = "sourcebook-aysle";

    private final CatalogUsageObserver usage = mock(CatalogUsageObserver.class);
    private final Publication aysle = publication(AYSLE, "Aysle");

    private CatalogBrowseService service(final AreaSource... sources) {
        return new CatalogBrowseService(List.of(sources), usage);
    }

    private static CatalogFilterCriteria groupedBy(final GroupingDimension dimension, final String... keys) {
        return new CatalogFilterCriteria("", Set.of(), Map.of(dimension, Set.of(keys)), "name", SortDirection.ASC);
    }

    private static List<String> names(final CatalogBrowseResult result) {
        return result.entries().stream().map(ResolvedEntry::entry).map(CatalogEntry::name).toList();
    }

    private static Deck deck(final String slug, final List<DeckCard> cards) {
        return new Deck(id("deck:" + slug), slug, "Deck " + slug, DeckType.COSM, "aysle", "Aysle", 1, cards);
    }

    @Test
    void deckSourcesMapListingAndAccessDecisionsOfTheDeckQuery() {
        DeckCatalogQuery decks = mock(DeckCatalogQuery.class);
        Deck owned = deck("owned", List.of(new DeckCard("01", AYSLE, 1)));
        Deck locked = deck("locked", List.of(new DeckCard("01", "deck-unknown", 1)));
        when(decks.listDecks()).thenReturn(List.of(owned));
        when(decks.peekDecks()).thenReturn(List.of(owned, locked));
        when(decks.findByIdentifier("owned")).thenReturn(new DeckAccess.Granted(owned, new TreeSet<>(Set.of(AYSLE)),
                new TreeSet<>()));
        when(decks.findByIdentifier("locked")).thenReturn(new DeckAccess.Teaser(locked,
                new TreeSet<>(Set.of(AYSLE, "deck-unknown"))));
        when(decks.findByIdentifier("gone")).thenReturn(new DeckAccess.Absent());
        AreaSource source = AreaSource.decks(decks);

        assertThat(source.area()).isEqualTo(CatalogArea.DECK);
        assertThat(List.<CatalogEntry>copyOf(source.findAllWithUsage())).containsExactly(owned);
        assertThat(List.<CatalogEntry>copyOf(source.peekAll())).containsExactly(owned, locked);
        assertThat(source.findByIdentifier("owned")).isEqualTo(new RawLookupResult.PublicEntry(owned));
        assertThat(source.findByIdentifier("gone")).isEqualTo(new RawLookupResult.NotFound());

        CatalogBrowseService service = service(source, source(CatalogArea.PUBLICATION, List.of(aysle)));
        assertThat(service.sources()).containsOnlyKeys(CatalogArea.DECK, CatalogArea.PUBLICATION);
        CatalogDetailResult teaser = service.findDetail(CatalogArea.DECK, "locked");
        assertThat(teaser).isEqualTo(new CatalogDetailResult.ReferenceTeaser(CatalogArea.DECK, locked.id(),
                locked.name(), List.of(new RequiredProductRef("deck-unknown", Optional.empty()),
                new RequiredProductRef(AYSLE, Optional.of(aysle)))));
        assertThat(service.findDetail(CatalogArea.DECK, "owned"))
                .isInstanceOfSatisfying(CatalogDetailResult.PublicReferenceEntry.class, entry -> {
                    assertThat(entry.entry()).isEqualTo(owned);
                    assertThat(entry.contentCounts()).isEmpty();
                    assertThat(entry.deckContributions()).isEmpty();
                });
    }

    @Test
    void publicReferenceSourcesListThroughTheTrackedQuery() {
        Article rules = new Article(id("article:rules"), "Rules", null, null, null);
        de.paladinsinn.torg.codex.domain.model.Tag magic = new de.paladinsinn.torg.codex.domain.model.Tag(
                id("tag:magic"), "Magic", null, null, null);
        CatalogQueryService<Article> articles = new CatalogQueryService<>(CatalogArea.ARTICLE,
                ServiceCoverageFixtures.memory(List.of(rules)), usage);
        CatalogQueryService<de.paladinsinn.torg.codex.domain.model.Tag> tags = new CatalogQueryService<>(
                CatalogArea.TAG, ServiceCoverageFixtures.memory(List.of(magic)), usage);
        CatalogQueryService<Publication> publications = new CatalogQueryService<>(CatalogArea.PUBLICATION,
                ServiceCoverageFixtures.memory(List.of(aysle)), usage);

        assertThat(List.<CatalogEntry>copyOf(AreaSource.articles(articles).findAllWithUsage())).containsExactly(rules);
        assertThat(List.<CatalogEntry>copyOf(AreaSource.tags(tags).findAllWithUsage())).containsExactly(magic);
        assertThat(List.<CatalogEntry>copyOf(AreaSource.publications(publications).findAllWithUsage()))
                .containsExactly(aysle);
        verify(usage).categoryAccessed(CatalogArea.ARTICLE);
        verify(usage).categoryAccessed(CatalogArea.TAG);
        verify(usage).categoryAccessed(CatalogArea.PUBLICATION);
    }

    @Test
    void anAreaWithoutSourceIsAWiringError() {
        CatalogBrowseService service = service();

        assertThatThrownBy(() -> service.browse(CatalogArea.SPELL, null)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SPELL");
        assertThatThrownBy(() -> service.findDetail(CatalogArea.SPELL, "x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void onlyAUsableAssignmentKeyAssignsAnEntryToAPublication() {
        Spell assigned = spell("Assigned", Set.of(AYSLE), null);

        assertThat(CatalogBrowseService.belongsToPublication(assigned, null)).isFalse();
        assertThat(CatalogBrowseService.belongsToPublication(assigned, " ")).isFalse();
        assertThat(CatalogBrowseService.belongsToPublication(assigned, AYSLE)).isTrue();
    }

    @Test
    void publicationFiltersApplyOnlyToProductBoundAreasWithAKnownPublication() {
        Article rules = new Article(id("article:rules"), "Rules", null, null, null);
        Spell fireball = spell("Fireball", Set.of(AYSLE), null);
        PublicationFilter byAysle = new PublicationFilter.ByUuid(aysle.id());
        CatalogFilterCriteria criteria = new CatalogFilterCriteria("", Set.of(), Map.of(), "name", SortDirection.ASC,
                byAysle);

        CatalogBrowseResult articles = service(source(CatalogArea.ARTICLE, List.of(rules)))
                .browse(CatalogArea.ARTICLE, criteria);
        assertThat(articles.publicationSelection()).isInstanceOf(PublicationSelection.None.class);
        assertThat(names(articles)).containsExactly("Rules");

        CatalogBrowseResult unwired = service(source(CatalogArea.SPELL, List.of(fireball)))
                .browse(CatalogArea.SPELL, criteria);
        assertThat(unwired.publicationSelection()).isInstanceOf(PublicationSelection.Unavailable.class);
        assertThat(unwired.entries()).isEmpty();

        CatalogBrowseResult mixed = service(source(CatalogArea.SPELL, List.of(fireball)),
                source(CatalogArea.PUBLICATION, List.of(rules, aysle))).browse(CatalogArea.SPELL, criteria);
        assertThat(mixed.publicationSelection()).isEqualTo(new PublicationSelection.Selected(aysle.id(), "Aysle"));
        assertThat(names(mixed)).containsExactly("Fireball");
    }

    @Test
    void cosmLabelsSkipSluglessCosmsAndForeignEntriesAndAreOfferedOnlyWithACosmFacet() {
        Cosm named = new Cosm(id("cosm:aysle"), "aysle", "Aysle Realm", null, Set.of(AYSLE), Map.of(), null, null);
        Cosm slugless = new Cosm(id("cosm:none"), null, "Nowhere", null, Set.of(AYSLE), Map.of(), null, null);
        Article stray = new Article(id("article:stray"), "Stray", null, null, null);
        AreaSource cosms = source(CatalogArea.COSM, List.of(named, slugless, stray));
        Item lamp = item("Lamp", "light", Set.of("aysle"));

        CatalogBrowseResult items = service(cosms, source(CatalogArea.ITEM, List.of(lamp)))
                .browse(CatalogArea.ITEM, CatalogFilterCriteria.empty());
        assertThat(items.availableCosms()).containsExactly(new FacetOption("aysle", "Aysle Realm", false));

        CatalogBrowseResult cosmBrowse = service(cosms).browse(CatalogArea.COSM, null);
        assertThat(cosmBrowse.availableCosms()).isEmpty();
        assertThat(cosmBrowse.appliedCriteria()).isEqualTo(CatalogFilterCriteria.empty());
    }

    @Test
    void cosmAndNameFiltersKeepOnlyMatchingEntriesAndToleratesMissingNames() {
        Item lamp = item("Lamp", "light", Set.of("aysle"));
        Item torch = item("Torch", "light", Set.of("tharkold"));
        Item unnamed = item(null, "light", Set.of("aysle"));
        Item blankName = item(" ", "light", Set.of("aysle"));
        CatalogBrowseService service = service(source(CatalogArea.ITEM, List.of(blankName, lamp, torch, unnamed)));

        assertThat(names(service.browse(CatalogArea.ITEM, new CatalogFilterCriteria("", Set.of("aysle"), Map.of(),
                "name", SortDirection.ASC)))).containsExactly("Lamp", null, " ");
        assertThat(names(service.browse(CatalogArea.ITEM, new CatalogFilterCriteria("orc", Set.of(), Map.of(),
                "name", SortDirection.ASC)))).containsExactly("Torch");
    }

    @Test
    void clearanceAndTypeFacetsFilterByTheEntriesOwnValues() {
        Item secret = new Item(id("item:secret"), "Secret", ClearanceLevel.ALPHA, Set.of(AYSLE), "relic", Set.of(),
                null, null, null, null, null, null, null, null, null, null, null);
        Item open = item("Open", "melee-weapon", Set.of());
        CatalogBrowseService service = service(source(CatalogArea.ITEM, List.of(secret, open)));

        CatalogBrowseResult alpha = service.browse(CatalogArea.ITEM, groupedBy(GroupingDimension.CLEARANCE, "alpha"));
        assertThat(names(alpha)).containsExactly("Secret");
        verify(usage).groupingAccessed(GroupingDimension.CLEARANCE, "alpha");

        CatalogBrowseResult melee = service.browse(CatalogArea.ITEM, groupedBy(GroupingDimension.ITEM_TYPE,
                "melee-weapon"));
        assertThat(names(melee)).containsExactly("Open");
        assertThat(melee.availableFacets().get(GroupingDimension.ITEM_TYPE)).containsExactly(
                new FacetOption("melee-weapon", "Melee Weapon", true), new FacetOption("relic", "Relic", false));
    }

    @Test
    void aGroupingWithoutFacetIsMatchedThroughTheDescriptorAndNeverCounted() {
        Cosm aysleCosm = new Cosm(id("cosm:aysle"), "aysle", "Aysle", null, Set.of(AYSLE), Map.of(), null, null);

        CatalogBrowseResult result = service(source(CatalogArea.COSM, List.of(aysleCosm)))
                .browse(CatalogArea.COSM, groupedBy(GroupingDimension.PERK_GROUP, "any"));

        assertThat(result.entries()).isEmpty();
        verify(usage, never()).groupingAccessed(any(), any());
    }

    @Test
    void listFacetsMapMembersToTheirListsAndIgnoreForeignOrMissingListSources() {
        Spell fireball = spell("Fireball", Set.of(AYSLE), null);
        Spell frost = spell("Frost", Set.of(AYSLE), null);
        SpellList lore = spellList("Aysle Lore", Set.of(AYSLE), List.of(fireball.id()));
        Article stray = new Article(id("article:stray"), "Stray Notes", null, null, null);
        CatalogBrowseService service = service(source(CatalogArea.SPELL, List.of(fireball, frost)),
                source(CatalogArea.SPELL_LIST, List.of(stray, lore)), source(CatalogArea.MIRACLE, List.of()),
                source(CatalogArea.POWER, List.of()), source(CatalogArea.POWER_LIST, List.of()));

        CatalogBrowseResult spells = service.browse(CatalogArea.SPELL, groupedBy(GroupingDimension.SPELL_LIST,
                "aysle-lore"));
        assertThat(names(spells)).containsExactly("Fireball");
        assertThat(spells.availableCosms()).isEmpty();
        assertThat(spells.availableFacets().get(GroupingDimension.SPELL_LIST)).containsExactly(
                new FacetOption("aysle-lore", "Aysle Lore", true), new FacetOption("stray-notes", "Stray Notes", false));

        CatalogBrowseResult miracles = service.browse(CatalogArea.MIRACLE, groupedBy(GroupingDimension.MIRACLE_LIST,
                "any"));
        assertThat(miracles.availableFacets().get(GroupingDimension.MIRACLE_LIST)).isEmpty();
        assertThat(service.browse(CatalogArea.POWER, null).availableFacets().get(GroupingDimension.POWER_LIST))
                .isEmpty();
        assertThat(service(source(CatalogArea.SPELL, List.of(fireball))).browse(CatalogArea.SPELL,
                groupedBy(GroupingDimension.SPELL_LIST, "aysle-lore")).entries()).isEmpty();
    }

    @Test
    void raceFacetsMatchRaceSlugsInPerkPrerequisites() {
        Race elf = new Race(id("race:elf"), "Elf", null, Set.of(AYSLE), true, Map.of(), null, null, null, null);
        Race dwarf = new Race(id("race:dwarf"), "Dwarf", null, Set.of(AYSLE), true, Map.of(), null, null, null, null);
        Perk elven = perk("Elven Grace", Set.of(AYSLE), null, "Elf only");
        Perk open = perk("Open Mind", Set.of(AYSLE), null, null);
        Perk blank = perk("Blank", Set.of(AYSLE), null, " ");
        Perk human = perk("Human Spirit", Set.of(AYSLE), null, "Human only");
        AreaSource perks = source(CatalogArea.PERK, List.of(elven, open, blank, human));

        CatalogBrowseResult elves = service(perks, source(CatalogArea.RACE, List.of(elf, dwarf)))
                .browse(CatalogArea.PERK, groupedBy(GroupingDimension.RACE, "elf"));
        assertThat(names(elves)).containsExactly("Elven Grace");
        assertThat(elves.availableFacets().get(GroupingDimension.RACE)).extracting(FacetOption::key)
                .containsExactly("dwarf", "elf");
        assertThat(elves.availableFacets().get(GroupingDimension.PERK_GROUP)).isEmpty();

        assertThat(service(perks).browse(CatalogArea.PERK, groupedBy(GroupingDimension.RACE, "elf")).entries())
                .isEmpty();
    }

    @Test
    void sortingPlacesEmptyValuesLastAndFallsBackToTheFirstColumn() {
        Cosm b = new Cosm(id("cosm:b"), "b", "Zulu", null, Set.of(AYSLE), Map.of(), null, null);
        Cosm a = new Cosm(id("cosm:a"), "a", "Yankee", null, Set.of(AYSLE), Map.of(), null, null);
        Cosm none = new Cosm(id("cosm:none"), null, "Alpha", null, Set.of(AYSLE), Map.of(), null, null);
        Cosm blank = new Cosm(id("cosm:blank"), " ", "Bravo", null, Set.of(AYSLE), Map.of(), null, null);
        CatalogBrowseService service = service(source(CatalogArea.COSM, List.of(b, none, a, blank)));

        assertThat(names(service.browse(CatalogArea.COSM, new CatalogFilterCriteria("", Set.of(), Map.of(), "slug",
                SortDirection.ASC)))).containsExactly("Yankee", "Zulu", "Alpha", "Bravo");
        assertThat(names(service.browse(CatalogArea.COSM, new CatalogFilterCriteria("", Set.of(), Map.of(),
                "unknown", SortDirection.DESC)))).containsExactly("Zulu", "Yankee", "Bravo", "Alpha");
    }

    @Test
    void embeddedReferencesListOnlyResolvableTargetsAndSkipEmptyOrUnwiredSections() {
        Spell fireball = spell("Fireball", Set.of(AYSLE), null);
        SpellList lore = spellList("Aysle Lore", Set.of(AYSLE), List.of(id("hidden"), fireball.id()));
        SpellList hiddenOnly = spellList("Hidden Lore", Set.of(AYSLE), List.of(id("hidden")));
        SpellList empty = spellList("Empty Lore", Set.of(AYSLE), List.of());
        AreaSource lists = source(CatalogArea.SPELL_LIST, List.of(lore, hiddenOnly, empty),
                slug -> new RawLookupResult.GrantedProduct(switch (slug) {
                    case "aysle-lore" -> lore;
                    case "hidden-lore" -> hiddenOnly;
                    default -> empty;
                }));

        CatalogBrowseService wired = service(lists, source(CatalogArea.SPELL, List.of(fireball)));
        assertThat(wired.findDetail(CatalogArea.SPELL_LIST, "aysle-lore"))
                .isInstanceOfSatisfying(CatalogDetailResult.GrantedProductEntry.class, detail ->
                        assertThat(detail.embeddedReferences()).containsExactly(Map.entry("Spells", List.of(
                                new LinkedEntryRef(fireball.id(), "Fireball", "fireball", CatalogArea.SPELL)))));
        assertThat(wired.findDetail(CatalogArea.SPELL_LIST, "hidden-lore"))
                .isInstanceOfSatisfying(CatalogDetailResult.GrantedProductEntry.class, detail ->
                        assertThat(detail.embeddedReferences()).isEmpty());
        assertThat(wired.findDetail(CatalogArea.SPELL_LIST, "empty-lore"))
                .isInstanceOfSatisfying(CatalogDetailResult.GrantedProductEntry.class, detail ->
                        assertThat(detail.embeddedReferences()).isEmpty());
        assertThat(service(lists).findDetail(CatalogArea.SPELL_LIST, "aysle-lore"))
                .isInstanceOfSatisfying(CatalogDetailResult.GrantedProductEntry.class, detail ->
                        assertThat(detail.embeddedReferences()).isEmpty());
    }

    @Test
    void grantedEntriesWithoutProductsListNoPublications() {
        Spell orphan = spell("Orphan", Set.of(), null);

        CatalogDetailResult detail = service(source(CatalogArea.SPELL, List.of(orphan),
                slug -> new RawLookupResult.GrantedProduct(orphan)), source(CatalogArea.PUBLICATION, List.of(aysle)))
                .findDetail(CatalogArea.SPELL, "orphan");

        assertThat(detail).isInstanceOfSatisfying(CatalogDetailResult.GrantedProductEntry.class,
                granted -> assertThat(granted.publications()).isEmpty());
    }

    @Test
    void publicationsWithoutUsableCodexIdCountNoContentAndContributeNoDecks() {
        Publication unregistered = new Publication(id("publication:none"), null, "Unregistered", 0, null, Set.of());
        Publication blank = new Publication(id("publication:blank"), " ", "Blank", 0, null, Set.of());
        Article stray = new Article(id("article:stray"), "Stray", null, null, null);
        Spell spell = spell("Fireball", Set.of(AYSLE), null);
        DeckCatalogQuery decks = mock(DeckCatalogQuery.class);
        AreaSource publications = source(CatalogArea.PUBLICATION, List.of(unregistered, blank, stray, aysle),
                slug -> new RawLookupResult.PublicEntry("blank".equals(slug) ? blank : unregistered));
        CatalogBrowseService service = new CatalogBrowseService(List.of(publications,
                source(CatalogArea.SPELL, List.of(spell), slug -> new RawLookupResult.Teaser(
                        (EntryAccess.Teaser<?>) EntryAccess.teaserOf(spell)))), usage, decks);

        for (String slug : List.of("unregistered", "blank")) {
            assertThat(service.findDetail(CatalogArea.PUBLICATION, slug))
                    .isInstanceOfSatisfying(CatalogDetailResult.PublicReferenceEntry.class, entry ->
                            assertThat(entry.contentCounts()).extracting(PublicationContentCount::count).containsOnly(0));
        }
        verify(decks).contributionsOf(" ");
        verifyNoMoreInteractions(decks);
        assertThat(service.findDetail(CatalogArea.SPELL, "fireball"))
                .isInstanceOfSatisfying(CatalogDetailResult.RestrictedTeaser.class, teaser ->
                        assertThat(teaser.requiredProducts()).containsExactly(new RequiredProductRef(AYSLE,
                                Optional.of(aysle))));
    }

    private static Item item(final String name, final String type, final Set<String> cosms) {
        UUID itemId = id("item:" + name);
        return new Item(itemId, name, null, Set.of(AYSLE), type, cosms, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    @Test
    void decklessDefaultExposesNoDecksAndNoContributions() {
        DeckCatalogQuery none = CatalogBrowseService.NO_DECKS;

        assertThat(none.listDecks()).isEmpty();
        assertThat(none.peekDecks()).isEmpty();
        assertThat(none.findByIdentifier("aysle-cosm")).isEqualTo(new DeckAccess.Absent());
        assertThat(none.contributionsOf("core-rulebook")).isEmpty();
    }
}
