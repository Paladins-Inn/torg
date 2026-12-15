/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.model.Article;

import java.util.List;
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
}
