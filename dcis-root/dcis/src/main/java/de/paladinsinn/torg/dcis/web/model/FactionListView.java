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
 * @param canCreate   whether the reader may create a faction (ORGA, ADMIN).
 * @param paging      the paging of the list.
 */
public record FactionListView(
        Frame frame,
        List<FactionRow> rows,
        boolean canCreate,
        Paging paging
) {
}
