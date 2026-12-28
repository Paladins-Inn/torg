/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.List;

/**
 * The calendar of the articles of one month (ADR-065), Monday first.
 *
 * @param month       the name of the month and the year in the language of the page.
 * @param previousUrl the previous month, or {@code null} for the first month that the calendar knows.
 * @param nextUrl     the next month, or {@code null} for the last month that the calendar knows.
 * @param todayUrl    the current month.
 * @param weekdays    the short names of the weekdays, Monday first.
 * @param weeks       the weeks of the month.
 * @param empty       whether the month has no article.
 */
public record CalendarView(String month, String previousUrl, String nextUrl, String todayUrl, List<String> weekdays,
                           List<Week> weeks, boolean empty) {
    /**
     * Copies the lists.
     */
    public CalendarView {
        weekdays = List.copyOf(weekdays);
        weeks = List.copyOf(weeks);
    }

    /**
     * @param days the seven days of the week.
     */
    public record Week(List<Day> days) {
        /**
         * Copies the days.
         */
        public Week {
            days = List.copyOf(days);
        }
    }

    /**
     * @param number  the day of the month.
     * @param other   whether the day belongs to the previous or next month.
     * @param today   whether the day is today.
     * @param entries the articles of the day; none for a day of another month.
     */
    public record Day(int number, boolean other, boolean today, List<Entry> entries) {
        /**
         * Copies the entries.
         */
        public Day {
            entries = List.copyOf(entries);
        }
    }

    /**
     * An article in the calendar.
     *
     * @param title    the headline.
     * @param language the language of the headline.
     * @param href     the detail page.
     */
    public record Entry(String title, String language, String href) {
    }
}
