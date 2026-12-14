/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list page and the HTMX result fragment.
 *
 * @param frame          the layout data.
 * @param q              the name filter.
 * @param cosms          the cosm select box.
 * @param clearances     the clearance select box.
 * @param includeRetired the "include retired" filter.
 * @param tiles          the operatives of the current page.
 * @param page           the current page, starting at 1.
 * @param pages          the number of pages.
 * @param total          the number of operatives found.
 * @param previousUrl    the previous page, {@code null} on the first.
 * @param nextUrl        the next page, {@code null} on the last.
 */
public record ListView(
        Frame frame,
        String q,
        List<Option> cosms,
        List<Option> clearances,
        boolean includeRetired,
        List<Tile> tiles,
        int page,
        int pages,
        long total,
        String previousUrl,
        String nextUrl
) {
}
