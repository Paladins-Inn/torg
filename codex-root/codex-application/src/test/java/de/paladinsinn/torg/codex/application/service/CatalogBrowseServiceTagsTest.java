package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.RawLookupResult;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.source;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tags for readers (ADR-035): the tag facet is built from the entries the reader may see, filters them by tag slug,
 * and readable detail results carry their tags while untaggable categories and missing sources carry none.
 */
class CatalogBrowseServiceTagsTest {
    private final Tag magic = new Tag(id("tag:magic"), "Magic", null, null, null);
    private final Tag fire = new Tag(id("tag:fire"), "Fire", null, magic.id(), null);
    private final Tag unused = new Tag(id("tag:unused"), "Unused", null, null, null);
    private final Spell fireball = spell("Fireball", Set.of("core-rulebook"), "Burns.");
    private final Spell shield = spell("Shield", Set.of("core-rulebook"), "Blocks.");
    private final Article rules = new Article(id("article:rules"), "Rules", null, "Text.", null);
    private final EntryTagPort assignments = (area, entries) -> Map.of(
            fireball.id(), Set.of(fire.id(), magic.id(), id("tag:vanished")), shield.id(), Set.of(magic.id()),
            rules.id(), Set.of(magic.id()));

    private CatalogBrowseService service(final boolean withTags) {
        var spells = source(CatalogArea.SPELL, List.of(fireball, shield),
                slug -> new RawLookupResult.GrantedProduct(fireball));
        var articles = source(CatalogArea.ARTICLE, List.of(rules), slug -> new RawLookupResult.PublicEntry(rules));
        var tags = source(CatalogArea.TAG, List.of(magic, fire, unused), slug -> new RawLookupResult.PublicEntry(magic));
        return new CatalogBrowseService(withTags ? List.of(spells, articles, tags) : List.of(spells, articles),
                CatalogUsageObserver.NO_OP, CatalogBrowseService.NO_DECKS, assignments);
    }

    private static CatalogFilterCriteria tagged(final String... tags) {
        return new CatalogFilterCriteria("", Set.of(), Map.of(), "name", CatalogFilterCriteria.SortDirection.ASC,
                null, Set.of(tags));
    }

    @Test
    void theFacetListsTheTagsOfTheVisibleEntriesByPath() {
        var result = service(true).browse(CatalogArea.SPELL, tagged("magic-fire"));

        assertThat(result.availableTags()).extracting(FacetOption::label, FacetOption::selected)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Magic", false),
                        org.assertj.core.groups.Tuple.tuple("Magic › Fire", false));
        assertThat(result.availableTags()).extracting(FacetOption::key).containsExactly("magic", "fire");
        assertThat(result.entries()).isEmpty();
    }

    @Test
    void theTagFilterKeepsTheEntriesCarryingASelectedTag() {
        var byFire = service(true).browse(CatalogArea.SPELL, tagged("fire"));
        var all = service(true).browse(CatalogArea.SPELL, tagged());

        assertThat(byFire.entries()).extracting(entry -> entry.entry().name()).containsExactly("Fireball");
        assertThat(byFire.availableTags()).filteredOn(FacetOption::selected).extracting(FacetOption::key)
                .containsExactly("fire");
        assertThat(byFire.appliedCriteria().hasActiveFilters()).isTrue();
        assertThat(all.entries()).hasSize(2);
        assertThat(all.appliedCriteria().hasActiveFilters()).isFalse();
    }

    @Test
    void readableDetailsCarryTheirTags() {
        var granted = (CatalogDetailResult.GrantedProductEntry) service(true).findDetail(CatalogArea.SPELL, "fireball");
        var article = (CatalogDetailResult.PublicReferenceEntry) service(true).findDetail(CatalogArea.ARTICLE, "rules");

        assertThat(granted.tags()).containsExactly(new CatalogDetailResult.TagRef("magic", "Magic"),
                new CatalogDetailResult.TagRef("fire", "Magic › Fire"));
        assertThat(article.tags()).containsExactly(new CatalogDetailResult.TagRef("magic", "Magic"));
    }

    @Test
    void untaggableCategoriesAndMissingTagSourcesHaveNoTags() {
        var tag = (CatalogDetailResult.PublicReferenceEntry) service(true).findDetail(CatalogArea.TAG, "magic");
        var noSource = service(false).browse(CatalogArea.SPELL, tagged());
        var empty = new CatalogBrowseService(List.of(source(CatalogArea.SPELL, List.of()),
                source(CatalogArea.TAG, List.of(magic))), CatalogUsageObserver.NO_OP, CatalogBrowseService.NO_DECKS,
                assignments).browse(CatalogArea.SPELL, tagged());

        assertThat(tag.tags()).isEmpty();
        assertThat(noSource.availableTags()).isEmpty();
        assertThat(empty.availableTags()).isEmpty();
        assertThat(CatalogBrowseService.taggable(CatalogArea.DECK)).isFalse();
        assertThat(CatalogBrowseService.taggable(CatalogArea.PUBLICATION)).isFalse();
        assertThat(CatalogBrowseService.taggable(CatalogArea.COSM)).isTrue();
    }

    @Test
    void criteriaNormalizeTagSlugs() {
        assertThat(tagged(" Magic ", "").tags()).containsExactly("magic");
        assertThat(new CatalogFilterCriteria("", Set.of(), Map.of(), "name", CatalogFilterCriteria.SortDirection.ASC,
                null, null).tags()).isEmpty();
    }
}
