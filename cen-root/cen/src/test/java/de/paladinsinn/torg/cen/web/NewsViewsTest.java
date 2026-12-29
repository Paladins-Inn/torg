/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.TickerItem;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The models of the templates (ADR-065, constitution VI): teasers and texts reach the templates as sanitised HTML, a
 * text shows only the images of its article, and the notes of another language and the dates are prepared.
 */
class NewsViewsTest {
    private static final UUID OWN = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID FOREIGN = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final Instant RELEASED = Instant.parse("2026-12-20T10:00:00.123Z");

    private NewsViews views;
    private CenFrame frame;

    @BeforeEach
    void setUp() {
        ImageQuery images = mock(ImageQuery.class);
        when(images.findById(any())).thenAnswer(call -> Optional.of(Image.builder().id(call.getArgument(0)).build()));
        when(images.findDetails(any())).thenAnswer(call -> images.findById(call.getArgument(0)));
        views = new NewsViews(new ArticleRenderer(List.of(new CenArticleImageResolver(images))), time(), images);
        frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "/cen", "Title", "delphi-council", List.of(),
                List.of(), null, null, null);
    }

    private static UserTime time() {
        UserTime time = mock(UserTime.class);
        when(time.date(any(Instant.class))).thenReturn("20 Dec 2026");
        when(time.zone()).thenReturn(ZoneId.of("Pacific/Kiritimati"));
        when(time.date(any(OffsetDateTime.class))).thenAnswer(
                call -> call.getArgument(0, OffsetDateTime.class).toLocalDate().toString());
        return time;
    }

    private static ArticleTeaser teaser(final String language, final boolean fallback, final UUID image,
                                        final Instant released) {
        return new ArticleTeaser(OWN, "delphi-council", SourceKind.MISSION, language, fallback, "Head",
                "Teaser with *emphasis*<script>alert(1)</script> ![own](image:" + OWN + ")", image, "SYN alt",
                LocalDate.of(2018, 3, 5), null, released);
    }

    @Test
    void aTeaserIsSanitisedAndLinksToTheDetailPageOfTheFactionOfThePage() {
        TeaserView view = views.teaser(frame, teaser("en", false, OWN, RELEASED));

        assertThat(view.href()).isEqualTo("/cen/news/" + OWN + "?faction=delphi-council");
        assertThat(view.kind()).isEqualTo("Mission");
        assertThat(view.html()).contains("<em>emphasis</em>", "<img src=\"/cen/images/" + OWN + "\" alt=\"own\"")
                .doesNotContain("<script");
        assertThat(view.image().src()).isEqualTo("/cen/images/" + OWN);
        assertThat(view.image().alt()).isEqualTo("SYN alt");
        assertThat(view.date()).isEqualTo("20 Dec 2026");
        assertThat(view.ced()).isEqualTo("2018-03-05");
        assertThat(view.cedIso()).isEqualTo("2018-03-05");
        assertThat(view.dateIso()).isEqualTo("2026-12-20T10:00:00Z");
        assertThat(view.otherLanguage()).isNull();
    }

    @Test
    void aTeaserWithoutImageAndReleaseInAnotherLanguageShowsItsLanguageAndNoImage() {
        TeaserView view = views.teaser(frame, teaser("de", true, null, null));

        assertThat(view.otherLanguage()).isEqualTo("In German");
        assertThat(view.language()).isEqualTo("de");
        assertThat(view.image()).isNull();
        assertThat(view.date()).isNull();
        assertThat(view.dateIso()).isNull();
        // without a title image the teaser may show no image at all
        assertThat(view.html()).doesNotContain("<img").contains("own");
    }

    @Test
    void theTextOfAnArticleShowsOnlyItsOwnImagesAndTheNoticeOfAnotherLanguage() {
        ArticleDetailView article = new ArticleDetailView(OWN, "synthetic-faction", "delphi-council",
                SourceKind.DECISION_POINT, "en", true, List.of("en"), "Head", "**Teaser**",
                "![own](image:" + OWN + ") ![foreign](image:" + FOREIGN + ") <iframe src=x></iframe>", OWN,
                "SYN alt", List.of(OWN), LocalDate.of(2018, 3, 5), null, RELEASED);
        CenFrame german = new CenFrame(WebTestTexts.texts().forLocale(Locale.GERMAN), "", "Head",
                "synthetic-faction", List.of(), List.of(), null, null, null);

        NewsArticleView view = views.article(german, article).article();

        assertThat(view.notice()).isEqualTo(
                "Dieser Artikel ist nicht auf Deutsch verfügbar. Stattdessen wird er auf Englisch angezeigt.");
        assertThat(view.kind()).isEqualTo("Wendepunkt");
        assertThat(view.teaserHtml()).contains("<strong>Teaser</strong>");
        assertThat(view.textHtml()).contains("<img src=\"/images/" + OWN + "\" alt=\"own\"", "foreign")
                .doesNotContain("/images/" + FOREIGN, "<iframe");
        assertThat(view.image().src()).isEqualTo("/images/" + OWN);
        assertThat(view.homeHref()).isEqualTo("/?faction=synthetic-faction");
        assertThat(views.article(frame, new ArticleDetailView(OWN, "delphi-council", "delphi-council",
                SourceKind.MISSION, "en", false, List.of("en"), "Head", "", "", null, "", List.of(), null, null,
                null))
                .article()).satisfies(plain -> {
                    assertThat(plain.notice()).isNull();
                    assertThat(plain.image()).isNull();
                    assertThat(plain.date()).isNull();
                    assertThat(plain.ced()).isNull();
                    assertThat(plain.cedIso()).isNull();
                });
    }

    @Test
    void unsavedFramingsReplaceOnlyThoseOfTheirImages() {
        ImageFraming top = ImageFraming.of(ImageFramingMode.FOCAL_POINT, 0.25, 0, null, null, null, null);
        ArticleTeaser teaser = teaser("en", false, OWN, RELEASED);

        assertThat(views.withFramings(Map.of(OWN, top)).teaser(frame, teaser).image().rendition().imageStyle())
                .contains("object-position:25% 0%");
        assertThat(views.withFramings(Map.of(FOREIGN, top)).teaser(frame, teaser).image())
                .isEqualTo(views.teaser(frame, teaser).image());
    }

    @Test
    void theMainPageHasTheHeadingTheTickerTheAreasAndTheLinksToFurtherArticles() {
        List<TickerItem> ticker = IntStream.range(0, 5)
                .mapToObj(index -> new TickerItem(SourceKind.NOTE_TO_OPERATIVES, UUID.randomUUID(), "Name " + index,
                        null, null))
                .toList();
        ArticleTeaser teaser = teaser("en", false, OWN, RELEASED);
        MainPageView news = new MainPageView("delphi-council", ticker, List.of(teaser), teaser,
                List.of(teaser, teaser), List.of(teaser, teaser, teaser),
                Set.of(SourceKind.NOTE_TO_OPERATIVES, SourceKind.REPORT, SourceKind.MISSION), true);

        HomePage page = views.home(frame, news);

        assertThat(page.heading()).isEqualTo("News of the Delphi Council");
        assertThat(page.ticker()).first().isEqualTo(new TickerEntry("Rumour", "Name 0"));
        assertThat(page.tickerSeconds()).isEqualTo(30);
        assertThat(page.lead()).isNotNull();
        assertThat(page.notes()).satisfies(section -> {
            assertThat(section.area()).isEqualTo("note-to-operatives");
            assertThat(section.title()).isEqualTo("Rumours");
            assertThat(section.teasers()).hasSize(1);
            assertThat(section.more()).containsExactly(new SectionView.More("More rumours",
                    "/cen/category/note-to-operatives?faction=delphi-council"));
        });
        assertThat(page.decisionPoints()).satisfies(section -> {
            assertThat(section.title()).isEqualTo("Turning points");
            assertThat(section.teasers()).hasSize(2);
            assertThat(section.more()).isEmpty();
        });
        assertThat(page.activities()).satisfies(section -> {
            assertThat(section.title()).isEqualTo("Missions and reports");
            assertThat(section.teasers()).hasSize(3);
            assertThat(section.more()).extracting(SectionView.More::label)
                    .containsExactly("More missions", "More reports");
        });
        assertThat(page.briefings()).isEqualTo("/cen/category/briefing?faction=delphi-council");
    }

    @Test
    void theTilesOfAllPartsOfTheMainPageReadTheirTitleImagesWithOneQuery() {
        ImageQuery images = mock(ImageQuery.class);
        when(images.findAllDetails(any())).thenReturn(List.of(Image.builder().id(OWN).build()));
        NewsViews tiles = new NewsViews(new ArticleRenderer(List.of(new CenArticleImageResolver(images))),
                time(), images);
        ArticleTeaser own = teaser("en", false, OWN, RELEASED);

        HomePage page = tiles.home(frame, new MainPageView("delphi-council", List.of(), List.of(own), own,
                List.of(own), List.of(own, teaser("en", false, null, RELEASED),
                        teaser("en", false, FOREIGN, RELEASED)), Set.of(), false));

        assertThat(page.lead().image().src()).isEqualTo("/cen/images/" + OWN);
        assertThat(page.decisionPoints().teasers().getFirst().image()).isEqualTo(page.lead().image());
        assertThat(page.notes().teasers().getFirst().image()).isEqualTo(page.lead().image());
        assertThat(page.activities().teasers()).extracting(TeaserView::image)
                .containsExactly(page.lead().image(), null, null);
        // the image inside a teaser text needs no query either
        assertThat(page.lead().html()).contains("<img src=\"/cen/images/" + OWN + "\"");
        verify(images).findAllDetails(Set.of(OWN, FOREIGN));
        verifyNoMoreInteractions(images);
    }

    @Test
    void anEmptyMainPageHasNoLeadAndTheShortestTicker() {
        HomePage page = views.home(frame, new MainPageView("delphi-council", Collections.emptyList(), List.of(), null,
                List.of(), List.of(), Set.of(), false));

        assertThat(page.lead()).isNull();
        assertThat(page.briefings()).isNull();
        assertThat(page.notes().teasers()).isEmpty();
        assertThat(page.tickerSeconds()).isEqualTo(NewsViews.TICKER_MIN_SECONDS);
    }

    @Test
    void aCategoryHasItsTilesThePagerAndTheSwitchWithOneQueryForTheImages() {
        ImageQuery images = mock(ImageQuery.class);
        when(images.findAllDetails(any())).thenReturn(List.of(Image.builder().id(OWN).build()));
        NewsViews tiles = new NewsViews(new ArticleRenderer(List.of(new CenArticleImageResolver(images))),
                time(), images);

        CategoryPage page = tiles.category(frame, SourceKind.MISSION, CategoryLayout.LIST,
                new CategoryView(List.of(teaser("en", false, OWN, RELEASED), teaser("en", false, FOREIGN, RELEASED)),
                        2, 3, 52), "25", ListPager.of("/page", Map.of(), new PageChoice(PageSize.LIST, true), 2, 3, 52));

        assertThat(page.layout()).isEqualTo(CategoryLayout.LIST);
        assertThat(page.teasers()).hasSize(2);
        assertThat(page.paging().links().previousUrl()).isEqualTo("/page?size=25&page=1");
        assertThat(page.paging().links().nextUrl()).isEqualTo("/page?size=25&page=3");
        assertThat(page.calendar()).isNull();
        assertThat(page.views()).extracting(CategoryPage.ViewLink::label).containsExactly("Tiles", "List", "Calendar");
        assertThat(page.views()).filteredOn(CategoryPage.ViewLink::current).extracting(CategoryPage.ViewLink::href)
                .containsExactly("/cen/category/mission?faction=delphi-council&view=list&size=25");
        assertThat(page.views()).extracting(CategoryPage.ViewLink::icon).doesNotHaveDuplicates();
        verify(images).findAllDetails(Set.of(OWN, FOREIGN));
        verifyNoMoreInteractions(images);
    }

    @Test
    void anUnknownViewIsShownAsTiles() {
        assertThat(CategoryLayout.of("calendar")).isEqualTo(CategoryLayout.CALENDAR);
        assertThat(CategoryLayout.of("CALENDAR")).isEqualTo(CategoryLayout.TILES);
        assertThat(CategoryLayout.of(null)).isEqualTo(CategoryLayout.TILES);
    }
}
