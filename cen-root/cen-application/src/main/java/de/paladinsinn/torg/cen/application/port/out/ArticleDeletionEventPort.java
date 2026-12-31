/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;

/**
 * Driven port: publishes the deletion of articles by an editor (ADR-065), with the rules of {@link ArticleEventPort}.
 */
@FunctionalInterface
public interface ArticleDeletionEventPort {
    /**
     * @param event the event.
     */
    void publish(ArticlesDeleted event);

    /**
     * An article that was released at least once was deleted; a deleted draft announces nothing. The adapter sends it
     * to other systems after the commit, like the events of {@link ArticleEventPort}.
     *
     * @param article the identifiers of the deleted article.
     */
    default void deleted(final ArticleKey article) {
        // A port that only serves the messages of the editors announces nothing.
    }
}
