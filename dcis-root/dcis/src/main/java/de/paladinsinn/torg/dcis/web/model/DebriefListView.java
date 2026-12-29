/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list of the debriefs.
 *
 * @param frame             the layout data.
 * @param includeDeleted    whether deleted debriefs are listed.
 * @param mayIncludeDeleted whether the reader may list deleted debriefs.
 * @param rows              the debriefs of the page.
 * @param paging            the paging of the list.
 */
public record DebriefListView(
        Frame frame,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        List<Row> rows,
        Paging paging
) {
    /**
     * @param url      the page of the debrief.
     * @param briefing the name of the mission of the briefing.
     * @param date     the localised date of the briefing.
     * @param success  the localised success.
     * @param deleted  whether the debrief is deleted.
     * @param restorable whether the reader may restore the debrief.
     * @param ced        the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
     */
    public record Row(String url, String briefing, String date, String success, boolean deleted,
                  boolean restorable, String ced) {
    }
}
