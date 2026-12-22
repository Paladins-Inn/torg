/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Set;

/**
 * The list of the briefings as tiles.
 *
 * @param frame             the layout data.
 * @param mine              whether only the briefings of the reader as commander are listed.
 * @param includeDeleted    whether deleted briefings are listed.
 * @param mayIncludeDeleted whether the reader may list deleted briefings: the own ones, or all for managers.
 * @param manager           whether the reader may restore every briefing, not only the own ones.
 * @param canCreate         whether the reader may create a briefing.
 * @param tiles             the briefings of the page.
 * @param restorable        the URLs of the deleted briefings of the page that the reader may restore: all for
 *                          managers, the own ones for commanders, decided by the id of the user profile (ADR-056).
 * @param paging            the paging.
 */
public record BriefingListView(
        Frame frame,
        boolean mine,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        boolean manager,
        boolean canCreate,
        List<BriefingTileView> tiles,
        Set<String> restorable,
        Paging paging
) {
}
