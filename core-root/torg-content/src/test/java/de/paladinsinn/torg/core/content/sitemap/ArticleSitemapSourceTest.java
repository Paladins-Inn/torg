/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The articles in the sitemap: one page per language with all versions and the English one as x-default (ADR-069). */
class ArticleSitemapSourceTest {

    @Test
    void anArticleInOneLanguageIsOnePageAndAVariantIsOnePagePerLanguage() {
        ArticleQuery articles = mock(ArticleQuery.class);
        when(articles.findAll()).thenReturn(List.of(
                new Article(UUID.randomUUID(), "imprint", "Imprint", "text"),
                new Article(UUID.randomUUID(), "about", "About", "text")));
        when(articles.languagesOf("imprint")).thenReturn(List.of(Locale.ENGLISH, Locale.GERMAN));
        when(articles.languagesOf("about")).thenReturn(List.of(Locale.ENGLISH));

        List<SitemapEntry> entries = new ArticleSitemapSource(articles).entries();

        List<SitemapAlternate> versions = List.of(
                new SitemapAlternate("en", "/articles/imprint?lang=en"),
                new SitemapAlternate("de", "/articles/imprint?lang=de"),
                new SitemapAlternate("x-default", "/articles/imprint?lang=en"));
        assertThat(entries).containsExactly(
                new SitemapEntry("/articles/imprint?lang=en", null, versions),
                new SitemapEntry("/articles/imprint?lang=de", null, versions),
                SitemapEntry.of("/articles/about"));
        verify(articles, never()).viewBySlug(anyString());
        verify(articles, never()).viewBySlug(anyString(), any());
    }

    @Test
    void anArticleWithoutLanguagesIsOnePage() {
        ArticleQuery articles = mock(ArticleQuery.class);
        when(articles.findAll()).thenReturn(List.of(new Article(UUID.randomUUID(), "gone", "Gone", "text")));
        when(articles.languagesOf("gone")).thenReturn(List.of());

        assertThat(new ArticleSitemapSource(articles).entries()).containsExactly(SitemapEntry.of("/articles/gone"));
    }

    @Test
    void theQueryIsRequired() {
        assertThatThrownBy(() -> new ArticleSitemapSource(null)).isInstanceOf(NullPointerException.class);
    }
}
