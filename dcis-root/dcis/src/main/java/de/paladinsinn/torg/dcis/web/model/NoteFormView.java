/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The create and edit form of a note to operatives.
 *
 * @param frame        the layout data.
 * @param create       whether a note is created.
 * @param action       the target of the form.
 * @param cancelUrl    where Cancel leads.
 * @param id           the id of the note; {@code null} when creating.
 * @param shownPublishDate the stored publish date, sent back hidden as an instant; {@code null} when creating.
 * @param shownFactions the assigned factions, sent back hidden.
 * @param name         the name.
 * @param factions     the factions to select, with the assigned ones selected.
 * @param description  the description.
 * @param internalNote the internal note.
 * @param publishDate  the publish date for the input.
 * @param start        the start for the input.
 * @param period       the period as ISO 8601 text.
 * @param historyEntry the text of the history entry.
 * @param historyUrl   the history fragment; {@code null} when creating.
 * @param errors       the translated errors.
 * @param imageUrl     the URL of the title image for the URL input; {@code null} for none.
 * @param imageSrc     the preview of the stored title image as the browser loads it; {@code null} for none.
 * @param ced          the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record NoteFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        String shownPublishDate,
        List<String> shownFactions,
        String name,
        List<Option> factions,
        String description,
        String internalNote,
        String publishDate,
        String start,
        String period,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        String imageUrl,
        String imageSrc,
        String ced
) {
}
