/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Objects;

/**
 * The file-based articles of the footer (ADR-054, ADR-065): {@code GET /articles/<slug>}, for example the imprint, the
 * changelog, the shared legal articles of torg-content, and the article {@code about} of {@code cen-data-open}. The
 * pages are public. An article is shown in the language of the reader if a variant {@code <slug>.<lang>.md} exists,
 * and in English otherwise, with a notice. An unknown slug answers 404.
 */
@Controller
public class InfoArticleController {
    /** The template of a file-based article. */
    static final String VIEW = "cen/pages/infoArticle";

    private final ArticleQuery articles;
    private final ArticleRenderer renderer;
    private final CenFrames frames;

    /**
     * @param articles the file-based articles.
     * @param renderer the Markdown renderer and sanitiser of torg-content.
     * @param frames   the page frames.
     */
    public InfoArticleController(final ArticleQuery articles, final ArticleRenderer renderer,
                                 final CenFrames frames) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.frames = Objects.requireNonNull(frames, "frames");
    }

    /**
     * @param slug    the slug of the article, the file name without extension and language.
     * @param faction the faction whose design the page uses, or {@code null} for {@code delphi-council}.
     * @param locale  the language of the reader.
     * @param request the request.
     * @param model   the model.
     * @return the template of the article.
     */
    @GetMapping("/articles/{slug:[a-z0-9]+(?:-[a-z0-9]+)*}")
    public String article(@PathVariable final String slug,
                          @RequestParam(name = CenFrames.FACTION, required = false) final String faction,
                          final Locale locale, final HttpServletRequest request, final Model model) {
        var article = articles.viewBySlug(slug, locale)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var frame = frames.frame(request, locale, article.title(), frames.knownOrNull(faction), false);
        String notice = ArticleLanguage.differs(article.language(), locale)
                ? frame.t().text("article.language-unavailable", locale.getDisplayLanguage(locale),
                        article.language().getDisplayLanguage(locale))
                : null;
        model.addAttribute("page", new InfoArticlePage(frame,
                renderer.render(article.text(), new ArticleRenderContext(frame.ctx(), null)),
                ArticleLanguage.of(articles.languagesOf(slug), article.language()), notice,
                article.language().toLanguageTag()));
        return VIEW;
    }
}
