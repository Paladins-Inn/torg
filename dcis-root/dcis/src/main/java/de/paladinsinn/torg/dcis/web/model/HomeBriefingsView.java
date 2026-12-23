/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The briefings with open places on the home page as list ({@code fragments/homeBriefings.jte}), the earliest first,
 * with the switch to the calendar and the paging.
 *
 * @param id          the HTML id of the list, target of the switch and of the paging.
 * @param t           the localizer.
 * @param listUrl     the URL of the list view.
 * @param calendarUrl the URL of the calendar view.
 * @param tiles       the briefings of the page.
 * @param paging      the paging of the list.
 */
public record HomeBriefingsView(String id, MessageLocalizer t, String listUrl, String calendarUrl,
                                List<BriefingTileView> tiles, Paging paging) {
}
