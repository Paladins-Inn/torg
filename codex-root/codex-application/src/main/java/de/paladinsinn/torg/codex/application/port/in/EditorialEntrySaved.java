/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.Objects;
import java.util.UUID;

/**
 * An editor created or changed a catalog entry (ADR-025): the payload of the domain event {@value #TYPE}, published in
 * the transaction of the change.
 *
 * @param area    the category of the entry.
 * @param entry   the id of the entry.
 * @param created {@code true} for a new entry.
 * @param editor  the user profile of the editor.
 */
public record EditorialEntrySaved(String area, UUID entry, boolean created, UUID editor) {
    /** The type of the domain event. */
    public static final String TYPE = "editorial-entry.saved";

    /**
     * Validates the event.
     */
    public EditorialEntrySaved {
        Objects.requireNonNull(area, "area");
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(editor, "editor");
    }
}
