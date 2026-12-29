/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

import java.util.List;

/**
 * The detail page of a note to operatives.
 *
 * @param frame        the layout data.
 * @param id           the id of the note.
 * @param name         the name.
 * @param factions     the translated names of the assigned factions.
 * @param description  the description.
 * @param internalNote the internal note; {@code null} if the reader may not see it.
 * @param published    the formatted publish date.
 * @param start        the formatted start.
 * @param end          the formatted end of the validity.
 * @param period       the period as ISO 8601 text.
 * @param created      the formatted creation time.
 * @param modified     the formatted time of the last change.
 * @param deleted      the formatted deletion time; {@code null} for an active note.
 * @param canEdit      whether the reader may change the note.
 * @param errors       the translated errors of an assignment.
 * @param assignable   the factions the note is not assigned to yet; empty if the reader may not assign.
 * @param editUrl      the edit page.
 * @param deleteUrl    the target of the delete form.
 * @param restoreUrl   the target of the restore form.
 * @param assignUrl    the target of the assign form.
 * @param historyUrl   the history fragment.
 * @param reportsUrl   the fragment of the Reports tab.
 * @param listUrl      the list page.
 * @param image        the title image as the browser loads it; {@code null} if there is none.
 * @param ced          the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record NoteDetailView(
        Frame frame,
        String id,
        String name,
        List<String> factions,
        String description,
        String internalNote,
        String published,
        String start,
        String end,
        String period,
        String created,
        String modified,
        String deleted,
        boolean canEdit,
        List<String> errors,
        List<Option> assignable,
        String editUrl,
        String deleteUrl,
        String restoreUrl,
        String assignUrl,
        String historyUrl,
        String reportsUrl,
        String listUrl,
        FramedImage image,
        String ced
) {
}
