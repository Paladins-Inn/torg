/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * An embedded list of briefings shown as calendar ({@code fragments/calendarResults.jte}): the Briefings tab of a
 * mission or an operative, and the Missions tab of a commander. The switch to the list and the month navigation swap
 * the element with the id in place.
 *
 * @param id          the HTML id of the list, target of the switch and of the month navigation.
 * @param listUrl     the URL of the list view.
 * @param calendarUrl the URL of the calendar view.
 * @param calendar    the calendar of the shown month.
 */
public record CalendarSectionView(String id, String listUrl, String calendarUrl, CalendarView calendar) {
}
