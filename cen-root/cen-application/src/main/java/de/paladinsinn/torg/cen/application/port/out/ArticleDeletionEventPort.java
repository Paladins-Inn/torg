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
}
