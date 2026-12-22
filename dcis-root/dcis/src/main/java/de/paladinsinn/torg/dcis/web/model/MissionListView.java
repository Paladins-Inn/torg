/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list of the missions.
 *
 * @param frame              the layout data.
 * @param q                  the text searched in the name.
 * @param includeDeleted     whether deleted missions are listed.
 * @param mayIncludeDeleted  whether the reader may list deleted missions.
 * @param canCreate          whether the reader may create a mission.
 * @param rows               the missions of the page as tiles.
 * @param paging             the paging.
 */
public record MissionListView(
        Frame frame,
        String q,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        boolean canCreate,
        List<MissionTileView> rows,
        Paging paging
) {
}
