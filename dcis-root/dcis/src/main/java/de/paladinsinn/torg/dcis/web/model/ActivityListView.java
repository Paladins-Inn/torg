/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import java.util.List;

/**
 * The briefings and reports of an operative or a commander as tiles.
 *
 * @param url               the URL of the list, target of the paging.
 * @param id                the HTML id of the list, target of the paging; unique on a page with several lists.
 * @param t                 the localizer.
 * @param tiles             the activities of the page, newest first.
 * @param includeDeleted    whether deleted activities are listed.
 * @param mayIncludeDeleted whether the reader may list and restore deleted activities.
 * @param manager           whether the reader opens deleted activities (ORGA, JUDGE, ADMIN); for another reader the
 *                          tile of a deleted activity loads no detail page but shows a toast.
 * @param csrf              the CSRF token of the reader for the restore actions; {@code null} for anonymous readers.
 * @param paging            the paging of the list.
 * @param calendarUrl       the URL of the calendar of the briefings of the list; {@code null} if the list offers none,
 *                          for example a list of reports.
 */
public record ActivityListView(
        String url,
        String id,
        MessageLocalizer t,
        List<ActivityView> tiles,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        boolean manager,
        CsrfViewModel csrf,
        Paging paging,
        String calendarUrl
) {
}
