/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Driving port: the changes of a catalog entry for its editors (ADR-025, ADR-066).
 *
 * <p>The entry must lie within the editorial scope of the caller, and so must each state that is shown: an entry may have
 * belonged to other publications before. A state outside the scope answers like a missing one. The values are source text
 * of the publications, so they never leave the editorial area.</p>
 */
public interface EditorialHistoryQuery {
    /** The largest page. */
    int MAX_PAGE_SIZE = 100;

    /**
     * Lists the revisions of an entry.
     *
     * @param area the category path segment
     * @param id   the entry
     * @param page the page, from zero on
     * @param size the size of a page, at most {@value #MAX_PAGE_SIZE}
     * @return a page of the revisions, the newest first
     * @throws EditorialCatalogException if the entry is missing or outside the scope, or the page is out of range
     */
    Revisions revisions(String area, UUID id, int page, int size);

    /**
     * Compares the values of an entry before and after a revision.
     *
     * @param area     the category path segment
     * @param id       the entry
     * @param revision the number of the revision
     * @return the changed fields that the editor sees
     * @throws EditorialCatalogException if the entry, the revision, or one of the two states is missing or outside the scope
     */
    Changes changes(String area, UUID id, long revision);

    /** What a revision did. */
    enum Kind {
        /** It created the entry, or the change log starts with it. */
        CREATED,
        /** It changed the entry. */
        CHANGED,
        /** It removed the entry. */
        REMOVED
    }

    /**
     * A revision without any value of the entry.
     *
     * @param revision the number
     * @param created  when it happened
     * @param actor    the user profile that acted; {@code null} for a job or an unknown one
     * @param kind     what it did
     * @param readable whether the caller may read its values
     */
    record Revision(long revision, Instant created, UUID actor, Kind kind, boolean readable) {
    }

    /**
     * A page of revisions.
     *
     * @param content the revisions
     * @param total   the number of all revisions
     */
    record Revisions(List<Revision> content, long total) {
        /** Copies the revisions. */
        public Revisions {
            content = List.copyOf(content);
        }
    }

    /**
     * The values before and after a revision.
     *
     * @param revision      the number of the revision
     * @param kind          what it did
     * @param previousKnown whether the values before it are known
     * @param changes       the changed fields, in the order of the form
     */
    record Changes(long revision, Kind kind, boolean previousKnown, List<Change> changes) {
        /** Copies the changes. */
        public Changes {
            changes = List.copyOf(changes);
        }
    }

    /**
     * A changed field with the same value forms as {@link EditorialCatalog.Record}.
     *
     * @param field  the descriptor of the field
     * @param before the value before; {@code null} if it was empty or is not known
     * @param after  the value after; {@code null} if it is empty
     */
    record Change(EditorialCatalog.Field field, Object before, Object after) {
    }
}
