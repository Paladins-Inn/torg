/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.NewsSection;
import de.paladinsinn.torg.cen.application.port.in.TickerItem;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The public pages (ADR-065): the layout of the main page, the Delphi Council default of decision points, the ticker
 * of public unprocessed objects, the detail page, and that drafts and source fields never reach readers.
 */
class NewsQueryServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final String SYNTHETIC = "synthetic-faction";
    private static final String DELPHI = FactionCatalogue.DEFAULT;
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of(DELPHI, SYNTHETIC));

    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private NewsQueryService service;
    private int counter;

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        service = new NewsQueryService(articles, sources, FACTIONS, Clock.fixed(NOW, ZoneOffset.UTC), 2);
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
    void theMainPageShowsTheLeadTheThreePredecessorsAndTheSectionsOfReleasedArticles() {
        SourceRef p1 = source(SourceKind.DECISION_POINT, days(50), true);
        SourceRef p2 = source(SourceKind.DECISION_POINT, days(40), true);
        SourceRef p3 = source(SourceKind.DECISION_POINT, days(30), true);
        SourceRef p4 = source(SourceKind.DECISION_POINT, days(20), true);
        SourceRef p5 = source(SourceKind.DECISION_POINT, days(10), true);
        Article ownLatest = released(SYNTHETIC, p5, days(1));
        released(DELPHI, p5, days(2));
        Article defaultP4 = released(DELPHI, p4, days(3));
        released(DELPHI, p3, days(4));
        released(SYNTHETIC, p2, days(5));
        released(DELPHI, p1, days(6));
        draft(SYNTHETIC, p1);

        SourceRef mission = source(SourceKind.MISSION, days(3), true);
        SourceRef olderMission = source(SourceKind.MISSION, days(4), true);
        SourceRef report = source(SourceKind.REPORT, days(2), false);
        Article newerMissionArticle = released(SYNTHETIC, mission, days(1));
        released(SYNTHETIC, olderMission, days(2));
        released(SYNTHETIC, report, days(1));
        articles.put(Article.builder().id(UUID.randomUUID()).faction(SYNTHETIC)
                .source(source(SourceKind.OPERATIVE, NOW, false)).state(ArticleState.RELEASED).released(NOW).build());

        MainPageView page = service.mainPage(SYNTHETIC, "en").orElseThrow();

        assertThat(page.faction()).isEqualTo(SYNTHETIC);
        assertThat(page.lead().articleId()).isEqualTo(ownLatest.id());
        assertThat(page.decisionPoints()).extracting(ArticleTeaser::articleId).hasSize(3)
                .startsWith(defaultP4.id());
        assertThat(page.decisionPoints()).extracting(ArticleTeaser::faction)
                .containsExactly(DELPHI, DELPHI, SYNTHETIC);
        assertThat(page.sections()).extracting(NewsSection::kind)
                .containsExactly(SourceKind.MISSION, SourceKind.REPORT);
        assertThat(page.sections().getFirst().articles()).extracting(ArticleTeaser::articleId).first()
                .isEqualTo(newerMissionArticle.id());
        assertThat(page.sections().getFirst().articles().getFirst()).satisfies(teaser -> {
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
    void theDelphiCouncilPageShowsOnlyItsOwnArticlesAndAnEmptyPageHasNoLead() {
        released(SYNTHETIC, source(SourceKind.DECISION_POINT, days(1), true), days(1));

        MainPageView page = service.mainPage(DELPHI, "de").orElseThrow();

        assertThat(page.lead()).isNull();
        assertThat(page.decisionPoints()).isEmpty();
        assertThat(page.sections()).isEmpty();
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
        assertThat(service.mainPage(SYNTHETIC, "de").orElseThrow().sections())
                .flatExtracting(NewsSection::articles).extracting(ArticleTeaser::happened).containsNull();
    }
}
