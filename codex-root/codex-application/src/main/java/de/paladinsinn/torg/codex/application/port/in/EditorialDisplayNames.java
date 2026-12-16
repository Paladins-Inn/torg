/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Driving port of editor display names shared by the admin browser and the admin API (FR-017, FR-018).
 *
 * <p>Every editor may change their own display name; the chief editor may change any editor's. Names are unique,
 * non-blank and at most {@link #MAX_LENGTH} characters long; they grant no permissions. Failures are reported as
 * {@link EditorialCatalogException}: {@code DENIED} for a foreign rename by a non-chief editor, {@code NOT_FOUND} for
 * an unknown or closed editor, and {@code INVALID} with an issue for the field {@value #FIELD} for blank, too long or
 * already used names. A rejected change leaves the stored name unchanged.
 */
public interface EditorialDisplayNames {

    /** Maximum length of a chosen display name. */
    int MAX_LENGTH = 100;

    /** Field key of display-name diagnostics. */
    String FIELD = "displayName";

    /**
     * A local editor as shown in the admin surfaces.
     * @param id local editor UUID
     * @param displayName unique display name
     * @param self whether this is the signed-in editor
     */
    record Editor(UUID id, String displayName, boolean self) {
    }

    /**
     * The signed-in editor.
     * @return the editor with its display name
     */
    Editor current();

    /**
     * The editors whose display name the caller may change: every active editor for the chief editor, otherwise
     * only the caller. Sorted by display name.
     * @return the editors
     */
    List<Editor> editors();

    /**
     * Changes an editor's display name.
     * @param editor local editor UUID
     * @param displayName proposed display name; surrounding whitespace is removed
     * @return the renamed editor
     */
    Editor rename(UUID editor, String displayName);
}
