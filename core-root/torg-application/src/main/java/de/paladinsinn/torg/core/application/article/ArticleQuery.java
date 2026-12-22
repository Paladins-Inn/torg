/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.article;

import de.paladinsinn.torg.core.domain.article.Article;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port for reading the articles that ship with the application as Markdown files (ADR-045).
 *
 * <p>Articles are public and read-only; their raw text is rendered through the caller's censor by the adapters,
 * exactly like catalog text.
 */
public interface ArticleQuery {

    /**
     * Lists every article, sorted by title.
     *
     * @return all articles
     */
    List<Article> findAll();

    /**
     * Finds an article by its stable id.
     *
     * @param id the article id
     * @return the article, or empty if none has this id
     */
    Optional<Article> findById(UUID id);

    /**
     * Finds an article by its reader slug.
     *
     * @param slug the slug, i.e. the file name without extension
     * @return the article, or empty if none has this slug
     */
    Optional<Article> findBySlug(String slug);

    /**
     * Opens an article for a reader: finds it by its slug and reports the view, if the article exists.
     *
     * @param slug the slug, i.e. the file name without extension
     * @return the article, or empty if none has this slug
     */
    Optional<Article> viewBySlug(String slug);

    /**
     * Lists every article in the language of the reader, sorted by title. An article without a variant in this
     * language is listed in English, the default (ADR-054).
     *
     * @param language the language of the reader, {@code null} for English
     * @return all articles
     */
    List<Article> findAll(Locale language);

    /**
     * Finds an article by its reader slug in the language of the reader, or in English if there is no variant.
     *
     * @param slug     the slug, i.e. the file name without extension and language
     * @param language the language of the reader, {@code null} for English
     * @return the article, or empty if none has this slug
     */
    Optional<Article> findBySlug(String slug, Locale language);

    /**
     * Opens an article for a reader in the language of the reader, and reports the view if the article exists.
     *
     * @param slug     the slug, i.e. the file name without extension and language
     * @param language the language of the reader, {@code null} for English
     * @return the article, or empty if none has this slug
     */
    Optional<Article> viewBySlug(String slug, Locale language);

    /**
     * Lists the languages in which an article exists: English, the default, first, then the variants sorted by
     * language code (ADR-054).
     *
     * @param slug the slug, i.e. the file name without extension and language
     * @return the languages of the article, empty if no article has this slug
     */
    List<Locale> languagesOf(String slug);
}
