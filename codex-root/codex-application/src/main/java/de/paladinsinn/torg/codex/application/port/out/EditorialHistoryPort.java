/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery.Kind;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port: the change log of the catalog entries (ADR-066). It knows no rights: the caller authorizes every state before
 * it shows a value of it.
 */
public interface EditorialHistoryPort {
    /**
     * @param area the category
     * @param id   the entry
     * @param page the page, from zero on
     * @param size the size of a page
     * @return a page of the revisions, the newest first
     */
    RevisionPage revisions(CatalogArea area, UUID id, int page, int size);

    /**
     * @param area     the category
     * @param id       the entry
     * @param revision the number of a revision
     * @return what the revision changed; empty if it did not change the entry
     */
    Optional<RecordedChange> change(CatalogArea area, UUID id, long revision);

    /**
     * A revision.
     *
     * @param revision the number
     * @param created  when it happened
     * @param actor    the user profile that acted, or {@code null}
     * @param kind     what it did
     */
    record Revision(long revision, Instant created, UUID actor, Kind kind) {
    }

    /**
     * A page of revisions.
     *
     * @param content the revisions
     * @param total   the number of all revisions
     */
    record RevisionPage(List<Revision> content, long total) {
    }

    /**
     * What a revision changed in an entry.
     *
     * @param kind          what it did
     * @param previousKnown whether the state before it is known
     * @param fields        the names of the changed fields
     * @param before        the complete entry before, or {@code null}
     * @param after         the complete entry after, or {@code null}
     */
    record RecordedChange(Kind kind, boolean previousKnown, Set<String> fields, CatalogEntry before, CatalogEntry after) {
    }
}
