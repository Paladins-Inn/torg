/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Driving port of the sitemap of Core Earth News (ADR-065, ADR-069): the released articles of all factions of the
 * catalogue, the only articles that a reader may open.
 */
@FunctionalInterface
public interface ReleasedArticleQuery {

    /**
     * @return the released articles, each once, in the order of the faction catalogue.
     */
    List<ReleasedArticle> released();

    /**
     * A released article.
     *
     * @param id           the id of the article.
     * @param lastModified the time of its last change, {@code null} if unknown.
     */
    record ReleasedArticle(UUID id, Instant lastModified) {
        /**
         * Checks the id.
         *
         * @param id           the id.
         * @param lastModified the time of the last change, may be {@code null}.
         */
        public ReleasedArticle {
            Objects.requireNonNull(id, "id");
        }
    }
}
