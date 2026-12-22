/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ArticleView;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The article pages of the UI (ADR-054): the article in the language of the session, rendered to sanitised HTML, and
 * the 404 page for an unknown slug.
 */
class ArticlePagesControllerTest {
    private final ArticleQuery articles = mock(ArticleQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final Frame frame = new Frame(null, "", "tpi", new Brand("DCIS", null), List.of(), List.of(), false, false, null, null,
            "/articles/imprint", List.of());
    private final ArticlePagesController controller = new ArticlePagesController(articles, new ArticleRenderer(),
            callers, selection, views);
    private final HttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();

    ArticlePagesControllerTest() {
        when(callers.from(null)).thenReturn(OperativeCaller.anonymous());
        when(selection.current(request)).thenReturn("tpi");
        when(views.frame(eq(request), any(), eq("tpi"))).thenReturn(frame);
    }

    @Test
    void anExistingArticleIsRenderedInTheLanguageOfTheSession() {
        Article german = new Article(UUID.fromString("d3d1c35c-fc50-42ab-92c0-9bd97c496594"), "imprint", "Impressum",
                "## Kontakt\n\n<script>x()</script>Text", Locale.GERMAN);
        when(articles.viewBySlug("imprint", Locale.GERMAN)).thenReturn(Optional.of(german));

        String page = controller.article("imprint", Locale.GERMAN, null, request, response, model);

        assertThat(page).isEqualTo("dcis/pages/article");
        assertThat(response.getStatus()).isEqualTo(200);
        ArticleView view = (ArticleView) model.getAttribute("view");
        assertThat(view.notice()).isNull();
        assertThat(view.title()).isEqualTo("Impressum");
        assertThat(view.html()).contains("<h2>Kontakt</h2>").doesNotContain("script");
    }

    @Test
    void anArticleWithoutVariantInTheRequestedLanguageIsShownInEnglishWithANote() {
        Frame localized = new Frame(TestLocalizer.create(), "", "tpi", new Brand("DCIS", null), List.of(), List.of(),
                false, false, null, null, "/articles/imprint", List.of());
        when(views.frame(eq(request), any(), eq("tpi"))).thenReturn(localized);
        Article english = new Article(UUID.fromString("d3d1c35c-fc50-42ab-92c0-9bd97c496594"), "imprint", "Imprint",
                "Text");
        when(articles.viewBySlug("imprint", Locale.FRENCH)).thenReturn(Optional.of(english));
        when(articles.languagesOf("imprint")).thenReturn(List.of(Locale.ENGLISH, Locale.GERMAN));

        String page = controller.article("imprint", Locale.FRENCH, null, request, response, model);

        assertThat(page).isEqualTo("dcis/pages/article");
        ArticleView view = (ArticleView) model.getAttribute("view");
        assertThat(view.title()).isEqualTo("Imprint");
        assertThat(view.notice()).contains("français", "anglais");
        assertThat(view.languages()).extracting(ArticleLanguage::tag).containsExactly("en", "de");
        assertThat(view.languages()).extracting(ArticleLanguage::current).containsExactly(true, false);
    }

    @Test
    void anUnknownArticleAnswersNotFound() {
        when(articles.viewBySlug("missing", Locale.ENGLISH)).thenReturn(Optional.empty());
        ErrorView error = new ErrorView(frame, "error.article-not-found.title", "error.article-not-found.text", "/");
        when(views.error(frame, "error.article-not-found.title", "error.article-not-found.text")).thenReturn(error);

        String page = controller.article("missing", Locale.ENGLISH, null, request, response, model);

        assertThat(page).isEqualTo("dcis/pages/error");
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(model.getAttribute("view")).isSameAs(error);
    }
}
