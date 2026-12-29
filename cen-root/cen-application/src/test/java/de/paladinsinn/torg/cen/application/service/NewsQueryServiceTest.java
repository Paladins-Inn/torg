/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.TickerItem;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The public pages (ADR-065): the areas of the main page, the category pages, the Delphi Council default of
 * decision points, the ticker of public unprocessed objects, the detail page, and that drafts and source fields never reach readers.
 */
class NewsQueryServiceTest {
    /** The page size of a category. */
    private static final int SIZE = 25;
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final String SYNTHETIC = "synthetic-faction";
    private static final String DELPHI = FactionCatalogue.DEFAULT;
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of(DELPHI, SYNTHETIC));

    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private InMemoryStores.Campaigns campaigns;
    private NewsQueryService service;
    private int counter;

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        campaigns = new InMemoryStores.Campaigns();
        service = service(1);
    }

    private NewsQueryService service(final long seed) {
        return new NewsQueryService(articles, sources, campaigns, FACTIONS, Clock.fixed(NOW, ZoneOffset.UTC), 2,
                new Random(seed));
    }

    private MainPageView mainPage(final String faction) {
        return service.mainPage(faction, "en").orElseThrow();
    }

    /** Released articles of the kind; the first one is released on the first of the days ago, each next one a day before. */
    private List<UUID> released(final SourceKind kind, final int count, final int firstDay) {
        return IntStream.range(0, count).mapToObj(index -> released(SYNTHETIC,
                source(kind, days(firstDay + index), true), days(firstDay + index)).id()).toList();
    }

    private static List<UUID> ids(final List<ArticleTeaser> teasers) {
        return teasers.stream().map(ArticleTeaser::articleId).toList();
    }

    private SourceRef source(final SourceKind kind, final Instant happened, final boolean visible) {
        SourceRef ref = new SourceRef(kind, new UUID(0, ++counter));
        sources.save(new SourceRecord(SourceObject.builder().ref(ref).version(1).name("SYN " + counter)
                .summary("SYN internal-free summary").happened(happened).dcisPublished(visible)
                .rated(visible ? NOW : null).build(), NOW));
        return ref;
    }

    private Article released(final String faction, final SourceRef ref, final Instant released) {
        ArticleVariant variant = new ArticleVariant("en", "SYN " + faction + " " + ref.id(), "SYN teaser",
                "SYN text");
        return articles.put(Article.draft(UUID.randomUUID(), faction, ref, variant, NOW).release(released));
    }

    private Article draft(final String faction, final SourceRef ref) {
        return articles.put(Article.draft(UUID.randomUUID(), faction, ref,
                new ArticleVariant("en", "SYN draft title", "SYN draft teaser", "SYN draft text"), NOW));
    }

    private static Instant days(final int days) {
        return NOW.minus(Duration.ofDays(days));
    }

    @Test
    void anUnknownFactionHasNoMainPage() {
        assertThat(service.mainPage("unknown-faction", "en")).isEmpty();
        assertThat(service.factions()).containsExactly(DELPHI, SYNTHETIC);
    }

    @Test
    void theMainPageShowsTheLatestReleaseAsLeadAndTheOtherAreasWithoutIt() {
        SourceRef p1 = source(SourceKind.DECISION_POINT, days(50), true);
        SourceRef p2 = source(SourceKind.DECISION_POINT, days(40), true);
        SourceRef p3 = source(SourceKind.DECISION_POINT, days(30), true);
        SourceRef p4 = source(SourceKind.DECISION_POINT, days(20), true);
        SourceRef p5 = source(SourceKind.DECISION_POINT, days(10), true);
        Article ownLatest = released(SYNTHETIC, p5, days(9));
        released(DELPHI, p5, days(2));
        Article defaultP4 = released(DELPHI, p4, days(3));
        Article defaultP3 = released(DELPHI, p3, days(4));
        Article ownP2 = released(SYNTHETIC, p2, days(5));
        draft(SYNTHETIC, p1);

        Article olderMission = released(SYNTHETIC, source(SourceKind.MISSION, days(4), true), days(2));
        Article mission = released(SYNTHETIC, source(SourceKind.MISSION, days(3), true), days(1));
        Article report = released(SYNTHETIC, source(SourceKind.REPORT, days(2), false), days(1).minusSeconds(1));
        Article note = released(SYNTHETIC, source(SourceKind.NOTE_TO_OPERATIVES, days(9), true), days(8));
        // released, but without a text for a reader
        articles.put(Article.builder().id(UUID.randomUUID()).faction(SYNTHETIC)
                .source(source(SourceKind.OPERATIVE, NOW, false)).state(ArticleState.RELEASED).released(NOW).build());

        MainPageView page = mainPage(SYNTHETIC);

        assertThat(page.faction()).isEqualTo(SYNTHETIC);
        assertThat(page.lead().articleId()).isEqualTo(mission.id());
        assertThat(ids(page.notes())).containsExactly(note.id());
        // by the happening, not by the release; the own article replaces the one of the Delphi Council
        assertThat(ids(page.decisionPoints())).containsExactly(ownLatest.id(), defaultP4.id(), defaultP3.id());
        assertThat(page.decisionPoints()).extracting(ArticleTeaser::faction)
                .containsExactly(SYNTHETIC, DELPHI, DELPHI);
        // missions and reports together, the latest release first
        assertThat(ids(page.activities())).containsExactly(report.id(), olderMission.id());
        assertThat(page.more()).containsExactly(SourceKind.DECISION_POINT);
        assertThat(ids(service.category(SYNTHETIC, SourceKind.DECISION_POINT, "en", 1, SIZE).orElseThrow().articles()))
                .contains(ownP2.id());
        assertThat(page.briefings()).isFalse();
        assertThat(page.lead()).satisfies(teaser -> {
            assertThat(teaser.title()).startsWith("SYN " + SYNTHETIC);
            assertThat(teaser.teaser()).isEqualTo("SYN teaser");
            assertThat(teaser.language()).isEqualTo("en");
            assertThat(teaser.fallbackLanguage()).isFalse();
            assertThat(teaser.happened()).isEqualTo(days(3));
        });
        // drafts never become teasers
        assertThat(page.decisionPoints()).extracting(ArticleTeaser::title).noneMatch(t -> t.contains("draft"));
    }

    @Test
    void theLeadCanBeTheDefaultDecisionPointOfTheDelphiCouncil() {
        released(SourceKind.REPORT, 1, 2);
        Article point = released(DELPHI, source(SourceKind.DECISION_POINT, days(9), true), days(1));
        released(DELPHI, source(SourceKind.MISSION, days(0), true), days(0));

        MainPageView page = mainPage(SYNTHETIC);

        assertThat(page.lead().articleId()).isEqualTo(point.id());
        assertThat(page.decisionPoints()).isEmpty();
        assertThat(page.activities()).hasSize(1);
        // the only decision point is the lead article, so there is none beyond the page
        assertThat(page.more()).isEmpty();
    }

    @Test
    void theNotesToOperativesAreARandomChoiceOfAllButTheLead() {
        List<UUID> all = released(SourceKind.NOTE_TO_OPERATIVES, 10, 1);

        MainPageView page = mainPage(SYNTHETIC);

        assertThat(page.lead().articleId()).isEqualTo(all.getFirst());
        assertThat(ids(page.notes())).hasSize(NewsQueryService.NOTES).doesNotHaveDuplicates()
                .isSubsetOf(all.subList(1, all.size()));
        assertThat(page.more()).containsExactly(SourceKind.NOTE_TO_OPERATIVES);
        // the source of the random numbers alone decides
        assertThat(ids(service(1).mainPage(SYNTHETIC, "en").orElseThrow().notes())).isEqualTo(ids(page.notes()));
        Set<UUID> seen = new HashSet<>();
        IntStream.range(0, 100).forEach(request -> seen.addAll(ids(mainPage(SYNTHETIC).notes())));
        assertThat(seen).containsExactlyInAnyOrderElementsOf(all.subList(1, all.size()));
    }

    @Test
    void aKindHasFurtherArticlesOnlyIfOneIsNotOnThePage() {
        released(SourceKind.OPERATIVE, 3, 0);
        released(SourceKind.NOTE_TO_OPERATIVES, NewsQueryService.NOTES, 1);
        released(SourceKind.DECISION_POINT, NewsQueryService.DECISION_POINTS, 1);
        List<UUID> missions = released(SourceKind.MISSION, NewsQueryService.ACTIVITIES, 1);

        assertThat(mainPage(SYNTHETIC).more()).isEmpty();
        assertThat(ids(mainPage(SYNTHETIC).activities())).isEqualTo(missions);

        // a newer report displaces the last mission, and an older one does not reach the page
        List<UUID> report = released(SourceKind.REPORT, 1, 1);
        assertThat(mainPage(SYNTHETIC).more()).containsExactly(SourceKind.MISSION);
        assertThat(ids(mainPage(SYNTHETIC).activities())).containsAll(report).hasSize(NewsQueryService.ACTIVITIES);
        released(SourceKind.REPORT, 1, 20);
        released(SourceKind.NOTE_TO_OPERATIVES, 1, 20);
        released(SourceKind.DECISION_POINT, 1, 20);
        assertThat(mainPage(SYNTHETIC).more()).containsExactlyInAnyOrder(SourceKind.MISSION, SourceKind.REPORT,
                SourceKind.NOTE_TO_OPERATIVES, SourceKind.DECISION_POINT);
    }

    @Test
    void thePageKnowsWhetherBriefingsExist() {
        released(SourceKind.BRIEFING, 1, 1);

        MainPageView page = mainPage(SYNTHETIC);

        assertThat(page.briefings()).isTrue();
        assertThat(page.lead().kind()).isEqualTo(SourceKind.BRIEFING);
        assertThat(page.notes()).isEmpty();
        assertThat(page.more()).isEmpty();
    }

    @Test
    void aCategoryHasPagesWithTheLatestReleaseFirst() {
        released(SourceKind.REPORT, 1, 0);
        int count = SIZE + 3;
        List<UUID> all = released(SourceKind.MISSION, count, 1);
        // articles of the same release keep a fixed order
        List<UUID> sameTime = IntStream.range(0, 2).mapToObj(index -> released(SYNTHETIC,
                source(SourceKind.MISSION, days(1), true), days(500)).id()).sorted().toList();

        CategoryView first = service.category(SYNTHETIC, SourceKind.MISSION, "en", 1, SIZE).orElseThrow();
        CategoryView second = service.category(SYNTHETIC, SourceKind.MISSION, "en", 2, SIZE).orElseThrow();

        assertThat(ids(first.articles())).isEqualTo(all.subList(0, SIZE));
        assertThat(ids(second.articles())).startsWith(all.get(count - 3)).endsWith(sameTime.get(0), sameTime.get(1));
        assertThat(first.page()).isEqualTo(1);
        assertThat(first.pages()).isEqualTo(2);
        assertThat(first.total()).isEqualTo(count + 2);
        assertThat(service.category(SYNTHETIC, SourceKind.MISSION, "en", 3, 10)).get().satisfies(third -> {
            assertThat(third.pages()).isEqualTo(3);
            assertThat(third.articles()).hasSize(count + 2 - 20);
        });
        for (int below : new int[] {0, -1, Integer.MIN_VALUE}) {
            assertThat(service.category(SYNTHETIC, SourceKind.MISSION, "en", below, SIZE)).contains(first);
        }
        assertThat(service.category(SYNTHETIC, SourceKind.MISSION, "en", Integer.MAX_VALUE, SIZE)).contains(second);
        assertThat(service.category(SYNTHETIC, SourceKind.BRIEFING, "en", 2, SIZE)).get().satisfies(empty -> {
            assertThat(empty.articles()).isEmpty();
            assertThat(empty.page()).isEqualTo(1);
            assertThat(empty.pages()).isEqualTo(1);
        });
        assertThat(service.category("unknown-faction", SourceKind.MISSION, "en", 1, SIZE)).isEmpty();
    }

    @Test
    void theDecisionPointsOfAnotherFactionIncludeTheDefaultsButNoOtherKindDoes() {
        SourceRef own = source(SourceKind.DECISION_POINT, days(1), true);
        Article ownArticle = released(SYNTHETIC, own, days(1));
        released(DELPHI, own, days(1));
        Article fallback = released(DELPHI, source(SourceKind.DECISION_POINT, days(2), true), days(2));
        released(DELPHI, source(SourceKind.MISSION, days(1), true), days(1));

        assertThat(ids(service.category(SYNTHETIC, SourceKind.DECISION_POINT, "en", 1, SIZE).orElseThrow().articles()))
                .containsExactly(ownArticle.id(), fallback.id());
        assertThat(service.category(SYNTHETIC, SourceKind.MISSION, "en", 1, SIZE).orElseThrow().articles()).isEmpty();
        assertThat(service.category(DELPHI, SourceKind.DECISION_POINT, "en", 1, SIZE).orElseThrow().articles()).hasSize(2);
    }

    private SourceRef dated(final SourceKind kind, final LocalDate ced, final Instant happened) {
        SourceRef ref = source(kind, happened, true);
        SourceRecord record = sources.records.get(ref);
        sources.save(new SourceRecord(record.source().toBuilder().ced(ced).build(), NOW));
        return ref;
    }

    @Test
    void theCalendarHasTheArticlesOfThePeriodByTheirCoreEarthDate() {
        LocalDate from = LocalDate.of(2018, 3, 1);
        LocalDate to = LocalDate.of(2018, 4, 1);
        released(SYNTHETIC, dated(SourceKind.REPORT, from.minusDays(1), days(7)), days(7));
        Article last = released(SYNTHETIC, dated(SourceKind.REPORT, to.minusDays(1), days(9)), days(1));
        Article second = released(SYNTHETIC, dated(SourceKind.REPORT, from, null), days(1));
        Article first = released(SYNTHETIC, dated(SourceKind.REPORT, from, days(3)), days(2));
        released(SYNTHETIC, dated(SourceKind.REPORT, to, days(7)), days(7));
        released(SYNTHETIC, source(SourceKind.REPORT, days(8), true), days(8));

        assertThat(ids(service.calendar(SYNTHETIC, SourceKind.REPORT, "en", from, to).orElseThrow()))
                .containsExactly(first.id(), second.id(), last.id());
        assertThat(service.calendar("unknown-faction", SourceKind.REPORT, "en", from, to)).isEmpty();
    }

    @Test
    void theCurrentDayIsTheOneOfTheCampaign() {
        assertThat(service.currentCed()).isEqualTo(Campaign.START);
        campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 0, LocalDate.of(2018, 3, 31)));
        assertThat(service.currentCed()).isEqualTo("2018-03-31");
    }

    @Test
    void theDecisionPointsAndTheTickerFollowTheCoreEarthDateBeforeTheRealTime() {
        LocalDate march = LocalDate.of(2018, 3, 1);
        SourceRef early = dated(SourceKind.DECISION_POINT, march, days(0));
        SourceRef late = dated(SourceKind.DECISION_POINT, march.plusDays(1), days(9));
        Article earlyArticle = released(SYNTHETIC, early, days(2));
        Article lateArticle = released(SYNTHETIC, late, days(3));
        released(SourceKind.MISSION, 1, 1);
        SourceRef lateMission = dated(SourceKind.MISSION, march.plusDays(1), days(9));
        SourceRef earlyMission = dated(SourceKind.MISSION, march, days(0));
        draft(SYNTHETIC, earlyMission);
        draft(SYNTHETIC, lateMission);

        MainPageView page = mainPage(SYNTHETIC);

        assertThat(ids(page.decisionPoints())).containsExactly(lateArticle.id(), earlyArticle.id());
        assertThat(page.decisionPoints().getFirst().ced()).isEqualTo(march.plusDays(1));
        assertThat(page.ticker()).extracting(TickerItem::sourceId, TickerItem::ced).containsExactly(
                org.assertj.core.groups.Tuple.tuple(lateMission.id(), march.plusDays(1)),
                org.assertj.core.groups.Tuple.tuple(earlyMission.id(), march));
        assertThat(service.article(lateArticle.id(), null, "en")).get()
                .satisfies(view -> assertThat(view.ced()).isEqualTo(march.plusDays(1)));
    }

    @Test
    void theDelphiCouncilPageShowsOnlyItsOwnArticlesAndAnEmptyPageHasNoLead() {
        released(SYNTHETIC, source(SourceKind.DECISION_POINT, days(1), true), days(1));

        MainPageView page = service.mainPage(DELPHI, "de").orElseThrow();

        assertThat(page.lead()).isNull();
        assertThat(page.decisionPoints()).isEmpty();
        assertThat(page.notes()).isEmpty();
        assertThat(page.activities()).isEmpty();
        assertThat(page.more()).isEmpty();
        assertThat(page.briefings()).isFalse();
        assertThat(page.ticker()).isEmpty();
    }

    @Test
    void theTickerShowsTheNamesOfPublicUnprocessedObjectsOnly() {
        SourceRef older = source(SourceKind.MISSION, days(3), true);
        SourceRef newer = source(SourceKind.DECISION_POINT, days(1), true);
        SourceRef newest = source(SourceKind.NOTE_TO_OPERATIVES, days(0), false);
        SourceRef hidden = source(SourceKind.MISSION, days(2), false);
        SourceRef report = source(SourceKind.REPORT, days(1), true);
        SourceRef missing = new SourceRef(SourceKind.MISSION, UUID.randomUUID());
        SourceRef oldest = source(SourceKind.MISSION, days(9), true);
        draft(SYNTHETIC, older);
        draft(SYNTHETIC, newer);
        draft(SYNTHETIC, newest);
        draft(SYNTHETIC, hidden);
        draft(SYNTHETIC, report);
        draft(SYNTHETIC, missing);
        draft(SYNTHETIC, oldest);
        released(SYNTHETIC, source(SourceKind.MISSION, days(1), true), days(1));

        List<TickerItem> ticker = service.mainPage(SYNTHETIC, "en").orElseThrow().ticker();

        // the size limit of 2 keeps the two latest public items
        assertThat(ticker).extracting(TickerItem::sourceId).containsExactly(newest.id(), newer.id());
        assertThat(ticker.getFirst().kind()).isEqualTo(SourceKind.NOTE_TO_OPERATIVES);
        assertThat(ticker.getFirst().name()).startsWith("SYN ");
        assertThat(ticker.getFirst().happened()).isEqualTo(days(0));
    }

    @Test
    void theDetailPageShowsReleasedArticlesOfTheFactionOrTheDelphiCouncilDefault() {
        SourceRef point = source(SourceKind.DECISION_POINT, days(1), true);
        Article delphi = released(DELPHI, point, days(1));
        Article ownDraft = draft(SYNTHETIC, point);

        assertThat(service.article(UUID.randomUUID(), null, "en")).isEmpty();
        assertThat(service.article(ownDraft.id(), null, "en")).isEmpty();
        assertThat(service.article(delphi.id(), null, "fr")).get().satisfies(view -> {
            assertThat(view.faction()).isEqualTo(DELPHI);
            assertThat(view.articleFaction()).isEqualTo(DELPHI);
            assertThat(view.language()).isEqualTo("en");
            assertThat(view.fallbackLanguage()).isTrue();
            assertThat(view.languages()).containsExactly("en");
            assertThat(view.text()).isEqualTo("SYN text");
            assertThat(view.teaser()).isEqualTo("SYN teaser");
            assertThat(view.kind()).isEqualTo(SourceKind.DECISION_POINT);
            assertThat(view.happened()).isEqualTo(days(1));
            assertThat(view.images()).isEmpty();
            assertThat(view.titleImage()).isNull();
            assertThat(view.released()).isEqualTo(days(1));
            assertThat(view.title()).startsWith("SYN");
            assertThat(view.articleId()).isEqualTo(delphi.id());
        });
        // the default for a faction without a released article of its own
        assertThat(service.article(delphi.id(), SYNTHETIC, "en")).get()
                .satisfies(view -> assertThat(view.faction()).isEqualTo(SYNTHETIC));
        assertThat(service.article(delphi.id(), "unknown-faction", "en")).isEmpty();

        articles.save(ownDraft.release(NOW));
        assertThat(service.article(delphi.id(), SYNTHETIC, "en")).isEmpty();
    }

    @Test
    void otherArticlesAreReadOnlyWithTheirOwnFaction() {
        SourceRef mission = source(SourceKind.MISSION, days(1), true);
        Article delphiMission = released(DELPHI, mission, days(1));
        Article own = released(SYNTHETIC, source(SourceKind.DECISION_POINT, days(1), true), days(1));

        assertThat(service.article(delphiMission.id(), SYNTHETIC, "en")).isEmpty();
        assertThat(service.article(own.id(), DELPHI, "en")).isEmpty();
        assertThat(service.article(own.id(), SYNTHETIC, "en")).isPresent();

        Article empty = articles.put(Article.builder().id(UUID.randomUUID()).faction(SYNTHETIC)
                .source(new SourceRef(SourceKind.MISSION, UUID.randomUUID())).state(ArticleState.RELEASED).build());
        assertThat(service.article(empty.id(), null, "en")).isEmpty();
        Article orphan = articles.put(Article.draft(UUID.randomUUID(), SYNTHETIC,
                new SourceRef(SourceKind.BRIEFING, UUID.randomUUID()), new ArticleVariant("de", "SYN", "SYN", "SYN"),
                NOW).release(NOW));
        assertThat(service.article(orphan.id(), null, "de")).get().satisfies(view -> {
            assertThat(view.happened()).isNull();
            assertThat(view.fallbackLanguage()).isFalse();
        });
        assertThat(service.category(SYNTHETIC, SourceKind.BRIEFING, "de", 1, SIZE).orElseThrow().articles())
                .extracting(ArticleTeaser::happened).containsOnlyNulls();
    }
}
