/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A save of an editor changed related catalog entries too (ADR-003, ADR-025), for example a perk that moved to the saved
 * perk group, or its previous group: the payload of the domain event {@value #TYPE}, published in the transaction of the
 * save right after {@link EditorialEntrySaved}. It is published only if the save changed at least one related entry.
 *
 * @param entries the changed related entries, in the order of the save; never empty.
 * @param editor  the user profile of the editor.
 */
public record EditorialEntriesRelated(List<Entry> entries, UUID editor) {
    /** The type of the domain event. */
    public static final String TYPE = "editorial-entries.related";

    /**
     * A changed related entry.
     *
     * @param area  the category of the entry.
     * @param entry the id of the entry.
     */
    public record Entry(String area, UUID entry) {
        /**
         * Validates the entry.
         */
        public Entry {
            Objects.requireNonNull(area, "area");
            Objects.requireNonNull(entry, "entry");
        }
    }

    /**
     * Validates the event and copies the entries.
     */
    public EditorialEntriesRelated {
        entries = List.copyOf(entries);
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("A related change names at least one entry");
        }
        Objects.requireNonNull(editor, "editor");
    }
}
