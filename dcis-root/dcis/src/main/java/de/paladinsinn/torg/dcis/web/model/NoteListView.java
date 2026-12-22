/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list page of the notes to operatives.
 *
 * @param frame             the layout data.
 * @param q                 the text searched in the name; {@code null} for none.
 * @param includeDeleted    whether deleted notes are listed.
 * @param mayIncludeDeleted whether the reader may list deleted notes.
 * @param canCreate         whether the reader may create a note.
 * @param newUrl            the page to create a note.
 * @param listUrl           the list page.
 * @param tiles             the notes of the page.
 * @param page              the current page, starting at 1.
 * @param pages             the number of pages.
 * @param total             the number of notes found.
 * @param previousUrl       the previous page; {@code null} on the first.
 * @param nextUrl           the next page; {@code null} on the last.
 */
public record NoteListView(
        Frame frame,
        String q,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        boolean canCreate,
        String newUrl,
        String listUrl,
        List<NoteTile> tiles,
        int page,
        int pages,
        long total,
        String previousUrl,
        String nextUrl
) {
}
