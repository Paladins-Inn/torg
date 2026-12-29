/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.Objects;
import java.util.UUID;

/**
 * An editor deleted a catalog entry (ADR-025): the payload of the domain event {@value #TYPE}, published in the
 * transaction of the deletion. No query finds a deleted entry any more, so the event carries its last state.
 *
 * @param area     the category of the entry.
 * @param entry    the last state of the entry, with its complete source; never pass it to a reader uncensored.
 * @param revision the revision of the deletion.
 * @param editor   the user profile of the editor.
 */
public record EditorialEntryDeleted(String area, CatalogEntry entry, long revision, UUID editor) {
    /** The type of the domain event. */
    public static final String TYPE = "editorial-entry.deleted";

    /**
     * Validates the event.
     */
    public EditorialEntryDeleted {
        Objects.requireNonNull(area, "area");
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(editor, "editor");
    }
}
