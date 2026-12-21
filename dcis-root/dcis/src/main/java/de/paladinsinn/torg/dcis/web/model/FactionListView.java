/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The faction list and its HTMX result fragment.
 *
 * @param frame       the layout data.
 * @param rows        the factions of the current page.
 * @param page        the current page, starting at 1.
 * @param pages       the number of pages.
 * @param total       the number of factions.
 * @param previousUrl the previous page, {@code null} on the first.
 * @param nextUrl     the next page, {@code null} on the last.
 */
public record FactionListView(
        Frame frame,
        List<FactionRow> rows,
        int page,
        int pages,
        long total,
        String previousUrl,
        String nextUrl
) {
}
