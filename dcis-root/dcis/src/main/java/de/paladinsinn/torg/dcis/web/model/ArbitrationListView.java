/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list of the arbitrations that the user may see (ADR-060), as a table or as tiles.
 *
 * @param frame             the layout data.
 * @param rows              the arbitrations of the page.
 * @param tiles             whether the arbitrations are shown as tiles.
 * @param includeConcluded  whether concluded arbitrations are listed too.
 * @param includeDeleted    whether deleted arbitrations are listed too.
 * @param mayIncludeDeleted whether the user may list deleted arbitrations ({@code ADMIN}, {@code JUDGE}, and
 *                          {@code ORGA}, ADR-007).
 * @param action            the target of the filter form.
 * @param listUrl           the list as a table with the same filter.
 * @param tilesUrl          the list as tiles with the same filter.
 * @param paging            the pager.
 */
public record ArbitrationListView(Frame frame, List<ArbitrationRow> rows, boolean tiles, boolean includeConcluded,
                                  boolean includeDeleted, boolean mayIncludeDeleted, String action, String listUrl,
                                  String tilesUrl, Paging paging) {
    /**
     * Copies the rows.
     *
     * @param frame             the layout data.
     * @param rows              the arbitrations of the page.
     * @param tiles             whether the arbitrations are shown as tiles.
     * @param includeConcluded  whether concluded arbitrations are listed too.
     * @param includeDeleted    whether deleted arbitrations are listed too.
     * @param mayIncludeDeleted whether the user may list deleted arbitrations.
     * @param action            the target of the filter form.
     * @param listUrl           the list as a table.
     * @param tilesUrl          the list as tiles.
     * @param paging            the pager.
     */
    public ArbitrationListView {
        rows = List.copyOf(rows);
    }
}
