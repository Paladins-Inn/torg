/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Revisions;
import de.paladinsinn.torg.cen.domain.Article;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port of the change log of the articles (ADR-066).
 */
public interface ArticleHistoryPort {
    /**
     * @param article the id of the article.
     * @param page    the page, starting at 0.
     * @param size    the size of a page.
     * @return the revisions of the article, the latest first.
     */
    Revisions revisions(UUID article, int page, int size);

    /**
     * @param article  the id of the article.
     * @param revision the number of the revision.
     * @return the states of the article before and after the revision; empty if the revision did not change it.
     */
    Optional<RecordedChange> change(UUID article, long revision);

    /** The parts of an article that the change log marks as changed. */
    enum Part {
        /** The publication state. */
        STATE,
        /** The notice about the source. */
        NOTICE,
        /** The time of the release. */
        RELEASED,
        /** The time of the withdrawal. */
        WITHDRAWN,
        /** The title image. */
        TITLE_IMAGE,
        /** The attached images. */
        IMAGES,
        /** The language variants, all together. */
        VARIANTS
    }

    /**
     * A recorded change.
     *
     * @param previousKnown whether the state before the change is known.
     * @param parts         the changed parts.
     * @param before        the article before; {@code null} for a new article or an unknown state.
     * @param after         the article after; {@code null} for a deleted article.
     */
    record RecordedChange(boolean previousKnown, Set<Part> parts, Article before, Article after) {
        /** Copies the parts. */
        public RecordedChange {
            parts = Set.copyOf(parts);
        }
    }
}
