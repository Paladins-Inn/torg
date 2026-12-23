/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/**
 * The months of the briefing calendars: the month a request asks for, today, and the range of a month in the time zone
 * of the UI ({@code torg.i18n.time-zone}). Every calendar of the pages uses it, so they all agree on the month.
 */
@Component
@RequiredArgsConstructor
public class CalendarMonths {
    private final FormDates dates;
    private final Clock clock;

    /**
     * @return today in the time zone of the UI.
     */
    public LocalDate today() {
        return LocalDate.now(clock.withZone(dates.zone()));
    }

    /**
     * @param month the month of the request as {@code yyyy-MM}; may be {@code null} or malformed.
     * @return the month; the current month if the value is missing or malformed.
     */
    public YearMonth shown(final String month) {
        YearMonth current = YearMonth.from(today());
        try {
            return month == null ? current : YearMonth.parse(month);
        } catch (DateTimeParseException invalid) {
            return current;
        }
    }

    /**
     * @param month the month.
     * @return the start of the first day of the month (inclusive).
     */
    public OffsetDateTime start(final YearMonth month) {
        return month.atDay(1).atStartOfDay(dates.zone()).toOffsetDateTime();
    }

    /**
     * @param month the month.
     * @return the start of the first day of the next month (exclusive end of the month).
     */
    public OffsetDateTime end(final YearMonth month) {
        return start(month.plusMonths(1));
    }
}
