/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.model.Article;

import java.util.List;

/**
 * Driven port for the read-only article store (ADR-045): the Markdown files that ship with the application.
 * Implementations behave like a read-only database table and may cache, because the files never change at runtime.
 */
public interface ArticleRepositoryPort {

    /**
     * Reads every article.
     *
     * @return all articles, in no particular order
     */
    List<Article> findAll();
}
