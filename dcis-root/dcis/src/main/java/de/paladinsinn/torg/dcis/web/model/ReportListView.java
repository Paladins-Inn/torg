/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list page of the reports.
 *
 * @param frame             the layout data.
 * @param commanders        the options of the commander filter, the selected one marked; empty if the reader may
 *                          not filter by commander.
 * @param from              the first day of the filter, formatted for the input; {@code null} for none.
 * @param to                the last day of the filter, formatted for the input; {@code null} for none.
 * @param includeDeleted    whether deleted reports are listed.
 * @param mayFilterCommander whether the reader may filter by commander (managers only).
 * @param mayIncludeDeleted whether the reader may list deleted reports: managers and commanders.
 * @param canCreate         whether the reader may hand in a report.
 * @param newUrl            the page to hand in a report.
 * @param listUrl           the list page.
 * @param tiles             the reports of the page, each with its restore right.
 * @param page              the current page, starting at 1.
 * @param pages             the number of pages.
 * @param total             the number of reports found.
 * @param previousUrl       the previous page; {@code null} on the first.
 * @param nextUrl           the next page; {@code null} on the last.
 */
public record ReportListView(
        Frame frame,
        List<Option> commanders,
        String from,
        String to,
        boolean includeDeleted,
        boolean mayFilterCommander,
        boolean mayIncludeDeleted,
        boolean canCreate,
        String newUrl,
        String listUrl,
        List<ReportEntry> tiles,
        int page,
        int pages,
        long total,
        String previousUrl,
        String nextUrl
) {
}
