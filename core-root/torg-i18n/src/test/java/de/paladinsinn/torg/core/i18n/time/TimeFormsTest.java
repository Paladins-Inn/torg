/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.DATE;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.DAYS;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.HOUR;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.MINUTE;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.MONTHS;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.PERIOD;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.WEEKS;
import static de.paladinsinn.torg.core.i18n.time.TimeInputPart.ZONE;
import static org.assertj.core.api.Assertions.assertThat;

class TimeFormsTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    private static TimeInputError error(TimeInputPart part, String code) {
        return new TimeInputError(part, code);
    }

    @Test
    void aDayStartsAtMidnightAndEndsAt235959InTheZoneOfTheUser() {
        assertThat(TimeForms.startOfDay("2026-12-01", BERLIN).value())
                .contains(OffsetDateTime.parse("2026-11-30T23:00:00Z"));
        assertThat(TimeForms.endOfDay(" 2026-12-01 ", BERLIN).value())
                .contains(OffsetDateTime.parse("2026-12-01T22:59:59Z"));
        assertThat(TimeForms.endOfDay("2026-07-01", BERLIN).value().orElseThrow().getOffset())
                .isEqualTo(ZoneOffset.UTC);
    }

    @Test
    void aMissingOrMalformedDayIsAnError() {
        assertThat(TimeForms.startOfDay(null, BERLIN).errors())
                .containsExactly(error(DATE, TimeInputError.DATE_REQUIRED));
        assertThat(TimeForms.endOfDay(" ", BERLIN).errors())
                .containsExactly(error(DATE, TimeInputError.DATE_REQUIRED));
        assertThat(TimeForms.startOfDay("2026-02-30", BERLIN).errors())
                .containsExactly(error(DATE, TimeInputError.DATE_INVALID));
    }

    @Test
    void aDateTimeIsParsedInTheChosenZone() {
        var result = TimeForms.dateTime("2026-12-24", "09", "05", "Europe/Berlin");

        assertThat(result.isValid()).isTrue();
        var value = result.value().orElseThrow();
        assertThat(value).isEqualTo(ZonedDateTime.of(2026, 12, 24, 9, 5, 0, 0, BERLIN));
        assertThat(TimeForms.utc(value)).isEqualTo(OffsetDateTime.parse("2026-12-24T08:05:00Z"));
        assertThat(TimeForms.utc(value).getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(TimeForms.dateTime("2026-12-24", "0", "55", " UTC ").value().orElseThrow())
                .isEqualTo(ZonedDateTime.of(2026, 12, 24, 0, 55, 0, 0, ZoneId.of("UTC")));
    }

    @Test
    void aTimeInTheGapOfADaylightSavingChangeMovesForward() {
        var value = TimeForms.dateTime("2026-03-29", "02", "30", "Europe/Berlin").value().orElseThrow();

        assertThat(value.toLocalTime()).hasToString("03:30");
    }

    @Test
    void everyMissingPartIsReportedAtOnce() {
        assertThat(TimeForms.dateTime("", null, " ", null).errors()).containsExactly(
                error(DATE, TimeInputError.DATE_REQUIRED), error(HOUR, TimeInputError.HOUR_REQUIRED),
                error(MINUTE, TimeInputError.MINUTE_REQUIRED), error(ZONE, TimeInputError.ZONE_REQUIRED));
        assertThat(TimeForms.dateTime("2026-12-24", "10", "00", " ").errors())
                .containsExactly(error(ZONE, TimeInputError.ZONE_REQUIRED));
    }

    @Test
    void everyInvalidPartIsReportedAtOnce() {
        assertThat(TimeForms.dateTime("tomorrow", "24", "60", "Mars/Base").errors()).containsExactly(
                error(DATE, TimeInputError.DATE_INVALID), error(HOUR, TimeInputError.HOUR_INVALID),
                error(MINUTE, TimeInputError.MINUTE_INVALID), error(ZONE, TimeInputError.ZONE_INVALID));
        assertThat(TimeForms.dateTime("2026-12-24", "-1", "x", "UTC").errors()).containsExactly(
                error(HOUR, TimeInputError.HOUR_INVALID), error(MINUTE, TimeInputError.MINUTE_INVALID));
        assertThat(TimeForms.dateTime("2026-12-24", "nine", "-5", "UTC").errors()).containsExactly(
                error(HOUR, TimeInputError.HOUR_INVALID), error(MINUTE, TimeInputError.MINUTE_INVALID));
    }

    @Test
    void minutesMustFollowTheFiveMinuteRaster() {
        assertThat(TimeForms.dateTime("2026-12-24", "10", "07", "UTC").errors())
                .containsExactly(error(MINUTE, TimeInputError.MINUTE_RASTER));
        for (var minute = 0; minute < 60; minute += 5) {
            assertThat(TimeForms.dateTime("2026-12-24", "10", String.valueOf(minute), "UTC").isValid())
                    .as("minute %d", minute).isTrue();
        }
    }

    @Test
    void aPeriodIsBuiltFromMonthsWeeksAndDays() {
        assertThat(TimeForms.period("3", "2", "1").value()).contains(Period.parse("P3M15D"));
        assertThat(TimeForms.period(" 1 ", "", null).value()).contains(Period.ofMonths(1));
        assertThat(TimeForms.period(null, "2", " ").value()).contains(Period.ofDays(14));
        assertThat(TimeForms.period("0", "0", "3").value()).contains(Period.ofDays(3));
    }

    @Test
    void anEmptyPeriodIsAnError() {
        assertThat(TimeForms.period("0", "", null).errors()).containsExactly(error(PERIOD, TimeInputError.PERIOD_EMPTY));
        assertThat(TimeForms.period(null, null, null).errors())
                .containsExactly(error(PERIOD, TimeInputError.PERIOD_EMPTY));
    }

    @Test
    void aTooLongPeriodIsAnError() {
        assertThat(TimeForms.period("0", String.valueOf(Integer.MAX_VALUE), "0").errors())
                .containsExactly(error(PERIOD, TimeInputError.PERIOD_EMPTY));
    }

    @Test
    void negativeOrMalformedPartsOfAPeriodAreErrors() {
        assertThat(TimeForms.period("-1", "two", "1.5").errors()).containsExactly(
                error(MONTHS, TimeInputError.MONTHS_INVALID), error(WEEKS, TimeInputError.WEEKS_INVALID),
                error(DAYS, TimeInputError.DAYS_INVALID));
    }

    @Test
    void theFieldsShowTheLocalTimeWithTheMinuteRoundedDownToTheRaster() {
        var value = OffsetDateTime.parse("2026-12-31T23:07:00Z");

        assertThat(TimeForms.fields(value, BERLIN)).isEqualTo(new DateTimeFields("2027-01-01", "00", "05",
                "Europe/Berlin"));
        assertThat(TimeForms.fields(OffsetDateTime.parse("2026-12-24T08:55:59Z"), ZoneId.of("UTC")))
                .isEqualTo(new DateTimeFields("2026-12-24", "08", "55", "UTC"));
        assertThat(TimeForms.fields(null, BERLIN)).isEqualTo(new DateTimeFields("", "", "", "Europe/Berlin"));
    }

    @Test
    void theDateFieldShowsTheDayInTheZoneOfTheUser() {
        assertThat(TimeForms.dateField(OffsetDateTime.parse("2026-12-31T23:30:00Z"), BERLIN)).isEqualTo("2027-01-01");
        assertThat(TimeForms.dateField(OffsetDateTime.parse("2026-12-31T23:30:00Z"), ZoneId.of("UTC")))
                .isEqualTo("2026-12-31");
        assertThat(TimeForms.dateField(null, BERLIN)).isEmpty();
    }

    @Test
    void anEndDateShowsTheSameDayAgain() {
        var end = TimeForms.endOfDay("2026-12-24", BERLIN).value().orElseThrow();

        assertThat(TimeForms.dateField(end, BERLIN)).isEqualTo("2026-12-24");
    }

    @Test
    void utilityClassCanBeInstantiatedReflectivelyOnlyForCoverage() throws Exception {
        var constructor = TimeForms.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
