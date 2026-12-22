/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ArticleView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Locale;

/**
 * The file-based articles of the UI, for example the imprint: {@code GET /articles/<slug>} (ADR-054). The pages are
 * public. The article is shown in the language of the session if a variant {@code <slug>.<lang>.md} exists, and in
 * English otherwise. An unknown slug answers 404.
 */
@Controller
@RequiredArgsConstructor
public class ArticlePagesController {
    /** The path of the article pages. */
    public static final String ARTICLES = "/articles";
    private static final String VIEW = "dcis/pages/article";
    private static final String VIEW_ERROR = "dcis/pages/error";

    private final ArticleQuery articles;
    private final ArticleRenderer renderer;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;

    /**
     * @param slug           the slug of the article, the file name without extension and language.
     * @param locale         the language of the session.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the article page, or the 404 page.
     */
    @GetMapping(ARTICLES + "/{slug:[a-z0-9]+(?:-[a-z0-9]+)*}")
    public String article(
            @PathVariable final String slug,
            final Locale locale,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        var frame = views.frame(request, callers.from(authentication), selection.current(request));
        return articles.viewBySlug(slug, locale)
                .map(article -> {
                    String notice = ArticleLanguage.differs(article.language(), locale)
                            ? frame.t().text("article.language-unavailable", locale.getDisplayLanguage(locale),
                                    article.language().getDisplayLanguage(locale))
                            : null;
                    model.addAttribute("view", new ArticleView(frame, article.title(), renderer.render(article.text()),
                            ArticleLanguage.of(articles.languagesOf(slug), article.language()), notice));
                    return VIEW;
                })
                .orElseGet(() -> {
                    response.setStatus(HttpStatus.NOT_FOUND.value());
                    model.addAttribute("view", views.error(frame, "error.article-not-found.title",
                            "error.article-not-found.text"));
                    return VIEW_ERROR;
                });
    }
}
