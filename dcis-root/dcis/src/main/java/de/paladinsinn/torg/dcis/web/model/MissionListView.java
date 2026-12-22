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
 * @param rows               the missions of the page.
 * @param paging             the paging.
 */
public record MissionListView(
        Frame frame,
        String q,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        boolean canCreate,
        List<Row> rows,
        Paging paging
) {
    /**
     * @param url       the detail page.
     * @param name      the name of the mission.
     * @param start     the localised start.
     * @param published whether the mission is published.
     * @param factions  the localised names of the factions, joined.
     * @param deleted   whether the mission is deleted.
     */
    public record Row(String url, String name, String start, boolean published, String factions, boolean deleted) {
    }
}
