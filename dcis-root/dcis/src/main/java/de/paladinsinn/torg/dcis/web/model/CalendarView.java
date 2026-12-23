/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * The calendar of the briefings of one month: the page {@code /briefings/calendar} and the calendars of the lists of
 * briefings ({@code fragments/briefingCalendar.jte}).
 *
 * @param frame       the layout data.
 * @param month       the localised name of the month and the year.
 * @param previousUrl the previous month.
 * @param nextUrl     the next month.
 * @param todayUrl    the current month.
 * @param weekdays    the localised weekday names, Monday first.
 * @param weeks       the weeks of the month.
 */
public record CalendarView(
        Frame frame,
        String month,
        String previousUrl,
        String nextUrl,
        String todayUrl,
        List<String> weekdays,
        List<Week> weeks
) {
    /**
     * @param days the seven days of the week.
     */
    public record Week(List<Day> days) {
    }

    /**
     * @param number  the day of the month.
     * @param other   whether the day belongs to the previous or next month.
     * @param today   whether the day is today.
     * @param entries the briefings of the day; none for a day of another month.
     */
    public record Day(int number, boolean other, boolean today, List<Link> entries) {
    }

    /**
     * One entry of the calendar, for example a briefing.
     *
     * @param date  the date and time of the entry; it decides the day.
     * @param label the text of the link.
     * @param url   the page of the entry.
     */
    public record Entry(OffsetDateTime date, String label, String url) {
    }
}
