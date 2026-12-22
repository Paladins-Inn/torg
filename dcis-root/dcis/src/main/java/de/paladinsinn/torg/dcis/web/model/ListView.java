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
 * @param includeDeleted the "include retired" filter.
 * @param canCreate      whether the reader may register an operative: every signed in user.
 * @param tiles          the operatives of the current page.
 * @param paging         the paging of the list.
 */
public record ListView(
        Frame frame,
        String q,
        List<Option> cosms,
        List<Option> clearances,
        boolean includeDeleted,
        boolean canCreate,
        List<Tile> tiles,
        Paging paging
) {
}
