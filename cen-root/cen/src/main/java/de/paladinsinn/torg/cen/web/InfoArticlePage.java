/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.content.article.ArticleLanguage;

import java.util.List;

/**
 * The model of the template {@code cen/pages/infoArticle.jte} of a file-based article (ADR-054), for example the
 * imprint or the article {@code about}.
 *
 * @param frame     the page frame.
 * @param html      the text rendered from Markdown and sanitised.
 * @param languages the languages of the article for the language flags of the shared fragment.
 * @param notice    the note that the article is shown in another language, or {@code null}.
 * @param language  the language tag of the shown variant.
 */
public record InfoArticlePage(CenFrame frame, String html, List<ArticleLanguage> languages, String notice,
                              String language) {
    /**
     * Copies the languages.
     */
    public InfoArticlePage {
        languages = List.copyOf(languages);
    }
}
