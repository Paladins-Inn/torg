/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Locale;

/**
 * Inbound reader UI controller serving the file-based articles {@code GET /articles/<slug>} (ADR-045) in the
 * language of the session, or in English if the article has no variant for it (ADR-054). There is no article index:
 * {@code /articles} itself has no handler and ends in the reader's not-found page.
 */
@Controller
@RequiredArgsConstructor
public class CodexArticleController {
    private final ArticleQuery articles;
    private final CodexViewMapper viewMapper;

    @Timed(value = "torg.codex.web.page", extraTags = {"page", "article"})
    @GetMapping("/articles/{slug:[a-z0-9]+(?:-[a-z0-9]+)*}")
    public String article(
            @PathVariable final String slug,
            final Locale locale,
            final Authentication authentication,
            final HttpServletResponse response,
            final Model model) {
        return articles.viewBySlug(slug, locale)
                .map(article -> {
                    response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
                    model.addAttribute("model", viewMapper.toArticleViewModel(article,
                            ArticleLanguage.of(articles.languagesOf(slug), article.language()), locale, authentication));
                    return "codex/pages/article";
                })
                .orElseGet(() -> CatalogPages.renderNotFound(viewMapper, null, authentication, response, model,
                        "Article not found", "There is no article at this address."));
    }
}
