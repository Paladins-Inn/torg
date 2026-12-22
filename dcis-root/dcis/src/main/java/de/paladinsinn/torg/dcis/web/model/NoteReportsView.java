/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The Reports tab of a note to operatives: all reports that answer the note and that the reader may see.
 *
 * @param t                 the localizer.
 * @param url               the URL of the fragment.
 * @param csrf              the CSRF token for the restore forms; {@code null} without token.
 * @param includeDeleted    whether deleted reports are listed.
 * @param mayIncludeDeleted whether the reader may list deleted reports: managers and commanders.
 * @param tiles             the reports of the page, each with its restore right.
 * @param page              the current page, starting at 1.
 * @param pages             the number of pages.
 * @param previousUrl       the previous page; {@code null} on the first.
 * @param nextUrl           the next page; {@code null} on the last.
 */
public record NoteReportsView(
        MessageLocalizer t,
        String url,
        CsrfViewModel csrf,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        List<ReportEntry> tiles,
        int page,
        int pages,
        String previousUrl,
        String nextUrl
) {
}
