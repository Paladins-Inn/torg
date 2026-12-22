/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.article;

import de.paladinsinn.torg.core.domain.article.Article;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Framework-independent implementation of {@link ArticleQuery} on top of the read-only {@link ArticleRepositoryPort}
 * (ADR-045). Lookups run over the (cached) full list; there are only a handful of articles.
 */
public final class ArticleQueryService implements ArticleQuery {
    private static final Comparator<Article> BY_TITLE = Comparator.comparing(Article::title, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Article::slug);

    private final ArticleRepositoryPort repository;
    private final ArticleViewObserver viewObserver;

    /**
     * Creates the service without reporting reader views.
     *
     * @param repository the read-only article store
     */
    public ArticleQueryService(final ArticleRepositoryPort repository) {
        this(repository, ArticleViewObserver.NO_OP);
    }

    /**
     * Creates the service.
     *
     * @param repository   the read-only article store
     * @param viewObserver receives every reader view of an existing article
     */
    public ArticleQueryService(final ArticleRepositoryPort repository, final ArticleViewObserver viewObserver) {
        this.repository = repository;
        this.viewObserver = viewObserver;
    }

    @Override
    public List<Article> findAll() {
        return findAll(null);
    }

    @Override
    public List<Article> findAll(final Locale language) {
        String wanted = language(language);
        Map<String, Article> variants = new HashMap<>();
        List<Article> chosen = new ArrayList<>();
        List<Article> all = repository.findAll();
        all.stream().filter(article -> article.language().getLanguage().equals(wanted))
                .forEach(article -> variants.put(article.slug(), article));
        all.stream().filter(Article::isDefaultLanguage)
                .forEach(article -> chosen.add(variants.getOrDefault(article.slug(), article)));
        return chosen.stream().sorted(BY_TITLE).toList();
    }

    @Override
    public Optional<Article> findById(final UUID id) {
        return findAll().stream().filter(article -> article.id().equals(id)).findFirst();
    }

    @Override
    public Optional<Article> findBySlug(final String slug) {
        return findBySlug(slug, null);
    }

    @Override
    public Optional<Article> findBySlug(final String slug, final Locale language) {
        return findAll(language).stream().filter(article -> article.slug().equals(slug)).findFirst();
    }

    @Override
    public Optional<Article> viewBySlug(final String slug) {
        return viewBySlug(slug, null);
    }

    @Override
    public Optional<Article> viewBySlug(final String slug, final Locale language) {
        Optional<Article> article = findBySlug(slug, language);
        article.ifPresent(found -> viewObserver.articleViewed(found.slug()));
        return article;
    }

    @Override
    public List<Locale> languagesOf(final String slug) {
        return repository.findAll().stream()
                .filter(article -> article.slug().equals(slug))
                .map(Article::language)
                .distinct()
                .sorted(Comparator.comparing((Locale language) -> !Locale.ENGLISH.equals(language))
                        .thenComparing(Locale::getLanguage))
                .toList();
    }

    private static String language(final Locale language) {
        return language == null ? Locale.ENGLISH.getLanguage() : language.getLanguage();
    }
}
