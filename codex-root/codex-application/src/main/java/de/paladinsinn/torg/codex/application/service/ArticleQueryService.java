/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.ArticleQuery;
import de.paladinsinn.torg.codex.application.port.out.ArticleRepositoryPort;
import de.paladinsinn.torg.codex.domain.model.Article;

import java.util.Comparator;
import java.util.List;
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

    /**
     * Creates the service.
     *
     * @param repository the read-only article store
     */
    public ArticleQueryService(final ArticleRepositoryPort repository) {
        this.repository = repository;
    }

    @Override
    public List<Article> findAll() {
        return repository.findAll().stream().sorted(BY_TITLE).toList();
    }

    @Override
    public Optional<Article> findById(final UUID id) {
        return repository.findAll().stream().filter(article -> article.id().equals(id)).findFirst();
    }

    @Override
    public Optional<Article> findBySlug(final String slug) {
        return repository.findAll().stream().filter(article -> article.slug().equals(slug)).findFirst();
    }
}
