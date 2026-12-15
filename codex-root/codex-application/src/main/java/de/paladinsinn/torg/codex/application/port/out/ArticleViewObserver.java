/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

/**
 * Driven port reporting that a reader opened a file-based article (ADR-045). Only invoked for an article that exists,
 * so the slugs it reports are bounded by the article files.
 */
@FunctionalInterface
public interface ArticleViewObserver {
    /** Observer that reports nothing. */
    ArticleViewObserver NO_OP = slug -> {
    };

    /**
     * Reports one view of an article.
     *
     * @param slug slug of the opened article
     */
    void articleViewed(String slug);
}
