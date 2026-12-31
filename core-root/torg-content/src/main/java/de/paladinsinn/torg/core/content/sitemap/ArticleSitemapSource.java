/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The file-based articles in the sitemap (ADR-054, ADR-069). An article in one language is one page
 * {@code /articles/<slug>}. An article with language variants is one page per language,
 * {@code /articles/<slug>?lang=<language>}, the switch of {@code torg-i18n} (ADR-044); each of them names all
 * versions and the English one as {@code x-default}, like the head of the article page. The source lists the articles
 * and their languages and never opens one, so it counts no view.
 */
public class ArticleSitemapSource implements SitemapEntrySource {
    private static final String PREFIX = "/articles/";

    private final ArticleQuery articles;

    /**
     * @param articles the read use case of the articles.
     */
    public ArticleSitemapSource(final ArticleQuery articles) {
        this.articles = Objects.requireNonNull(articles, "articles");
    }

    @Override
    public List<SitemapEntry> entries() {
        List<SitemapEntry> entries = new ArrayList<>();
        for (Article article : articles.findAll()) {
            String path = PREFIX + article.slug();
            List<Locale> languages = articles.languagesOf(article.slug());
            if (languages.size() <= 1) {
                entries.add(SitemapEntry.of(path));
                continue;
            }
            List<SitemapAlternate> alternates = new ArrayList<>();
            languages.forEach(language -> alternates.add(new SitemapAlternate(language.getLanguage(),
                    withLanguage(path, language.getLanguage()))));
            alternates.add(new SitemapAlternate(SitemapAlternate.X_DEFAULT,
                    withLanguage(path, Locale.ENGLISH.getLanguage())));
            languages.forEach(language -> entries.add(
                    new SitemapEntry(withLanguage(path, language.getLanguage()), null, alternates)));
        }
        return entries;
    }

    private static String withLanguage(final String path, final String language) {
        return path + "?lang=" + language;
    }
}
