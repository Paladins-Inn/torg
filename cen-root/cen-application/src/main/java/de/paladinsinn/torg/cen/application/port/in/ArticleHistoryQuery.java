/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.EditorCaller;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port of the changes of an article (ADR-065, ADR-066). Only an editor of the faction of the article reads them. An
 * article outside the scope of the editor counts as missing.
 */
public interface ArticleHistoryQuery {
    /**
     * @param caller  the editor.
     * @param article the id of the article.
     * @param page    the page, starting at 0.
     * @param size    the size of a page.
     * @return the revisions of the article, the latest first; empty if the article is missing or outside the scope.
     */
    Optional<Revisions> revisions(EditorCaller caller, UUID article, int page, int size);

    /**
     * @param caller   the editor.
     * @param article  the id of the article.
     * @param revision the number of the revision.
     * @return the changed values; empty if the article or the revision is missing, or if the article or one of the compared
     *         states is outside the scope.
     */
    Optional<Changes> changes(EditorCaller caller, UUID article, long revision);

    /** What happened to the article. */
    enum Kind {
        /** The article is new. */
        CREATED,
        /** The article changed. */
        CHANGED,
        /** The article was deleted. */
        REMOVED
    }

    /** The fields that an editor sees, in their order. */
    enum Field {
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
        /** The title of a language variant. */
        TITLE,
        /** The teaser of a language variant. */
        TEASER,
        /** The text of a language variant. */
        TEXT,
        /** The alternative text of the title image of a language variant. */
        TITLE_IMAGE_ALT
    }

    /**
     * A revision.
     *
     * @param revision the technical number.
     * @param created  the time of the change.
     * @param actor    the user profile that acted; {@code null} for an event of the DCIS and for a job.
     * @param kind     what happened.
     */
    record Revision(long revision, Instant created, UUID actor, Kind kind) {
    }

    /**
     * A page of revisions.
     *
     * @param content the revisions of the page.
     * @param total   the number of all revisions.
     */
    record Revisions(List<Revision> content, long total) {
        /** Copies the list. */
        public Revisions {
            content = List.copyOf(content);
        }
    }

    /**
     * The changed values of a revision.
     *
     * @param previousKnown whether the state before the change is known.
     * @param changes       the changed values.
     */
    record Changes(boolean previousKnown, List<Change> changes) {
        /** Copies the list. */
        public Changes {
            changes = List.copyOf(changes);
        }
    }

    /**
     * A changed value.
     *
     * @param field    the field.
     * @param language the language of the variant; {@code null} for a field of the article itself.
     * @param before   the value before, or {@code null}.
     * @param after    the value after, or {@code null}.
     */
    record Change(Field field, String language, Object before, Object after) {
    }
}
