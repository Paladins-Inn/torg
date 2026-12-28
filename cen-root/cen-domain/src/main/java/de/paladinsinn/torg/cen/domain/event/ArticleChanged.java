/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * An editor changed an article (ADR-065). The event stays inside the application.
 *
 * @param article the id of the article.
 * @param change  the kind of the change.
 */
public record ArticleChanged(UUID article, Change change) {
    /** The kinds of the changes. */
    public enum Change {
        /** The text of a language, the title image, or the framing of an image was stored. */
        SAVED,
        /** The text of a language was deleted. */
        VARIANT_DELETED,
        /** An image was attached. */
        IMAGE_ADDED,
        /** An image was detached. */
        IMAGE_REMOVED,
        /** The article was released for publication. */
        RELEASED,
        /** The released article was withdrawn. */
        WITHDRAWN,
        /** The notice about the source object was removed. */
        NOTICE_ACKNOWLEDGED
    }

    /**
     * Validates the event.
     */
    public ArticleChanged {
        Objects.requireNonNull(article, "article");
        Objects.requireNonNull(change, "change");
    }
}
