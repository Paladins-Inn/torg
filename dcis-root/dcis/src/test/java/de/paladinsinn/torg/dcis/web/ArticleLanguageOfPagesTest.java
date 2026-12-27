/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ArticleView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeView;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The language of the shown article variant (A11Y-14, WCAG 3.1.2): the article page and the home page hand it to the
 * templates, which set it as {@code lang} of the article, also when the article is shown in a fallback language.
 */
class ArticleLanguageOfPagesTest {
    private static final UUID ID = UUID.fromString("d3d1c35c-fc50-42ab-92c0-9bd97c496594");

    private final ArticleQuery articles = mock(ArticleQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(TestLocalizer.create(), "", "f", new Brand("DCIS", null), List.of(),
            List.of(), false, false, null, null, "/", List.of());

    ArticleLanguageOfPagesTest() {
        when(callers.from(null)).thenReturn(OperativeCaller.anonymous());
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
    }

    @Test
    void theArticlePageCarriesTheLanguageOfTheShownVariant() {
        when(articles.viewBySlug("imprint", Locale.GERMAN))
                .thenReturn(Optional.of(new Article(ID, "imprint", "Impressum", "Text", Locale.GERMAN)));

        articlePages().article("imprint", Locale.GERMAN, null, request, response, model);

        assertThat(((ArticleView) model.getAttribute("view")).language()).isEqualTo("de");
    }

    @Test
    void anArticleInAFallbackLanguageCarriesTheFallbackLanguage() {
        when(articles.viewBySlug("changelog", Locale.FRENCH))
                .thenReturn(Optional.of(new Article(ID, "changelog", "Changelog", "Text")));
        when(articles.languagesOf("changelog")).thenReturn(List.of(Locale.ENGLISH));

        articlePages().article("changelog", Locale.FRENCH, null, request, response, model);

        ArticleView view = (ArticleView) model.getAttribute("view");
        assertThat(view.notice()).isNotNull();
        assertThat(view.language()).isEqualTo("en");
    }

    @Test
    void theHomePageCarriesTheLanguageOfItsArticle() {
        when(articles.viewBySlug("home", Locale.FRENCH))
                .thenReturn(Optional.of(new Article(ID, "home", "Bienvenue", "Texte", Locale.FRENCH)));

        homePages().home(null, null, 1, Locale.FRENCH, null, request, response, model);

        HomeView view = (HomeView) model.getAttribute("view");
        assertThat(view.articleTitle()).isEqualTo("Bienvenue");
        assertThat(view.articleLanguage()).isEqualTo("fr");
    }

    @Test
    void theHomePageWithoutArticleHasNoArticleLanguage() {
        when(articles.viewBySlug("home", Locale.ENGLISH)).thenReturn(Optional.empty());

        homePages().home(null, null, 1, Locale.ENGLISH, null, request, response, model);

        assertThat(((HomeView) model.getAttribute("view")).articleLanguage()).isNull();
    }

    @Test
    void theShortConstructorOfTheHomeViewHasNoArticleLanguage() {
        assertThat(new HomeView(frame, null, null, List.of(), null, null).articleLanguage()).isNull();
    }

    private ArticlePagesController articlePages() {
        return new ArticlePagesController(articles, new ArticleRenderer(), callers, selection, views);
    }

    private HomePagesController homePages() {
        BulletinBoardQuery board = mock(BulletinBoardQuery.class);
        when(board.activeNotes("f", null)).thenReturn(List.of());
        when(board.openBriefings("f", null, new PageRequest(0, BriefingViewMapper.PAGE_SIZE),
                OperativeCaller.anonymous())).thenReturn(new Page<BriefingTeaser>(List.of(), 0,
                BriefingViewMapper.PAGE_SIZE, 0));
        FormDates dates = mock(FormDates.class);
        when(dates.zone()).thenReturn(ZoneId.of("UTC"));
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
        return new HomePagesController(articles, new ArticleRenderer(), board, callers, selection, views,
                mock(HomeViewMapper.class), new CalendarMonths(dates, clock));
    }
}
