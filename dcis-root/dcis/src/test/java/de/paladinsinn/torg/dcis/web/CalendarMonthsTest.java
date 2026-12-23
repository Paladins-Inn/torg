/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The months of the briefing calendars in the time zone of the UI: today, the requested month with the current month
 * as fallback, and the range of a month.
 */
class CalendarMonthsTest {
    private final TorgI18nProperties properties = new TorgI18nProperties();
    // 23:30 UTC on the last day of the year is already the next year in Berlin
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T23:30:00Z"), ZoneOffset.UTC);
    private final CalendarMonths months;

    CalendarMonthsTest() {
        properties.setTimeZone(ZoneId.of("Europe/Berlin"));
        months = new CalendarMonths(new FormDates(properties), clock);
    }

    @Test
    void todayIsTheDayInTheTimeZoneOfTheUi() {
        assertThat(months.today()).isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void theRequestedMonthIsShownAndAMissingOrMalformedOneFallsBackToTheCurrentMonth() {
        assertThat(months.shown("2026-03")).isEqualTo(YearMonth.of(2026, 3));
        assertThat(months.shown(null)).isEqualTo(YearMonth.of(2027, 1));
        assertThat(months.shown("March")).isEqualTo(YearMonth.of(2027, 1));
    }

    @Test
    void aMonthRunsFromItsFirstDayToTheFirstDayOfTheNextMonth() {
        assertThat(months.start(YearMonth.of(2026, 3))).isEqualTo(OffsetDateTime.parse("2026-03-01T00:00:00+01:00"));
        assertThat(months.end(YearMonth.of(2026, 3))).isEqualTo(OffsetDateTime.parse("2026-04-01T00:00:00+02:00"));
    }
}
