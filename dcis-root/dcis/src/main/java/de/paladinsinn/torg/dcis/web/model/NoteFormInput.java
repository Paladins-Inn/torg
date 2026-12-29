/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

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
 * @param shownPublishDate the publish date that the form showed, as an instant; {@code null} for a new note.
 * @param shownFactions the slugs of the factions that the form showed as assigned; a faction that somebody else
 *         removed meanwhile does not come back.
 * @param imageUrl     the external URL or the stored URL of the title image; blank for none.
 * @param imageFile    the uploaded title image, if any; it replaces the URL.
 * @param imageRemove  whether the user removes the title image; {@code null} if the check box is missing.
 * @param ced          the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
     * @param ced the Core Earth Date (CED).
 */
public record NoteFormInput(
        String name,
        List<String> factions,
        String description,
        String internalNote,
        String publishDate,
        String start,
        String period,
        String historyEntry,
        String shownPublishDate,
        List<String> shownFactions,
        String imageUrl,
        MultipartFile imageFile,
        Boolean imageRemove,
        String ced
) {
    // Explicit constructor: it keeps the form without image fields (tests, older callers) and leaves them empty.
    public NoteFormInput(final String name, final List<String> factions, final String description,
                         final String internalNote, final String publishDate, final String start, final String period,
                         final String historyEntry, final String ced) {
        this(name, factions, description, internalNote, publishDate, start, period, historyEntry, null, null, null,
                null, null, ced);
    }

    /**
     * @return whether the user removes the title image.
     */
    public boolean removesImage() {
        return Boolean.TRUE.equals(imageRemove);
    }
}
