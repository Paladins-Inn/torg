/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The briefings of a mission as tiles in the Briefings tab of the mission ({@code fragments/missionBriefings.jte}).
 *
 * @param id          the HTML id of the list, target of the switch to the calendar.
 * @param t           the localizer.
 * @param listUrl     the URL of the list view.
 * @param calendarUrl the URL of the calendar view.
 * @param tiles       the briefings of the mission, the latest first.
 */
public record MissionBriefingsView(String id, MessageLocalizer t, String listUrl, String calendarUrl,
                                   List<BriefingTileView> tiles) {
}
