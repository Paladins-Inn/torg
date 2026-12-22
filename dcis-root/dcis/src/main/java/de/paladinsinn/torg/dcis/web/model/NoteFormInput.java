/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The submitted fields of the form of a note to operatives.
 *
 * @param name         the name.
 * @param factions     the slugs of the assigned factions.
 * @param description  the description.
 * @param internalNote the internal note.
 * @param publishDate  the publish date as the input shows it.
 * @param start        the start as the input shows it.
 * @param period       the period as ISO 8601 text.
 * @param historyEntry the text of the history entry.
 * @param version      the version the user opened; {@code null} or blank for a new note.
 */
public record NoteFormInput(
        String name,
        java.util.List<String> factions,
        String description,
        String internalNote,
        String publishDate,
        String start,
        String period,
        String historyEntry,
        String version
) {
}
