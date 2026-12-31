/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.event.ArticleChanged;

/**
 * Driven port: publishes the changes of the articles by the editors (ADR-065). The adapter hands an event to the
 * listeners of the application synchronously, in the transaction of the calling use case.
 *
 * <p>The default methods announce what readers see to other systems: a release, a change of a released article that a
 * reader sees, whether an editor or an event of the DCIS made it, and a withdrawal. Drafts announce nothing. The
 * adapter sends them after the commit and drops them on a rollback; a port that only serves the messages of the editors
 * ignores them.</p>
 */
@FunctionalInterface
public interface ArticleEventPort {
    /**
     * @param event the event.
     */
    void publish(ArticleChanged event);

    /**
     * An article was released, for the first time or again after a withdrawal.
     *
     * @param article the article as a reader sees it.
     */
    default void released(final PublishedArticle article) {
        // A port that only serves the messages of the editors announces nothing.
    }

    /**
     * A released article changed in a way that a reader sees.
     *
     * @param article the article as a reader sees it after the change.
     */
    default void updated(final PublishedArticle article) {
        // A port that only serves the messages of the editors announces nothing.
    }

    /**
     * A released article was withdrawn.
     *
     * @param article the identifiers of the article.
     */
    default void withdrawn(final ArticleKey article) {
        // A port that only serves the messages of the editors announces nothing.
    }
}
