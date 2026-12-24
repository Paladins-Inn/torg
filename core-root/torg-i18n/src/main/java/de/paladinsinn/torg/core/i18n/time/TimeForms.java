/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Converts between form fields and stored values (ADR-044). Stored timestamps are UTC; the fields show the local time
 * of a zone. Every method takes the zone as argument; {@link UserTime} supplies the zone of the user.
 *
 * <p>Local times that a daylight saving change skips move forward by the length of the gap; local times that occur
 * twice use the earlier offset ({@link java.time.LocalDateTime#atZone(ZoneId)}).</p>
 */
public final class TimeForms {
    /** The step of the minute select. */
    public static final int MINUTE_STEP = 5;
    /** The end of a day for an end date: 23:59:59. */
    public static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);

    private static final int MAX_HOUR = 23;
    private static final int MAX_MINUTE = 59;

    private TimeForms() {
    }

    /**
     * @param date the value of a {@code type="date"} field.
     * @param zone the zone of the user.
     * @return the start of the day (00:00) in the zone, as UTC timestamp.
     */
    public static FormResult<OffsetDateTime> startOfDay(String date, ZoneId zone) {
        return day(date, zone, LocalTime.MIDNIGHT);
    }

    /**
     * @param date the value of a {@code type="date"} field.
     * @param zone the zone of the user.
     * @return the end of the day (23:59:59) in the zone, as UTC timestamp.
     */
    public static FormResult<OffsetDateTime> endOfDay(String date, ZoneId zone) {
        return day(date, zone, END_OF_DAY);
    }

    private static FormResult<OffsetDateTime> day(String date, ZoneId zone, LocalTime time) {
        var errors = new ArrayList<TimeInputError>();
        var day = date(date, errors);
        if (day.isEmpty()) {
            return FormResult.invalid(errors);
        }
        return FormResult.valid(utc(day.get().atTime(time).atZone(zone)));
    }

    /**
     * Parses the fields of a date and time input. All fields are checked, so the result holds every error at once.
     *
     * @param date   the value of the {@code type="date"} field.
     * @param hour   the value of the hour select, {@code 0} to {@code 23} (leading zeros allowed).
     * @param minute the value of the minute select, a multiple of five from {@code 0} to {@code 55}.
     * @param zoneId the IANA zone id of the zone select.
     * @return the local date and time in the zone; use {@link #utc(ZonedDateTime)} for the stored value and
     *         {@link ZonedDateTime#getZone()} for the zone.
     */
    public static FormResult<ZonedDateTime> dateTime(String date, String hour, String minute, String zoneId) {
        var errors = new ArrayList<TimeInputError>();
        var day = date(date, errors);
        var h = number(hour, TimeInputPart.HOUR, TimeInputError.HOUR_REQUIRED, TimeInputError.HOUR_INVALID,
                MAX_HOUR, errors);
        var m = number(minute, TimeInputPart.MINUTE, TimeInputError.MINUTE_REQUIRED, TimeInputError.MINUTE_INVALID,
                MAX_MINUTE, errors);
        if (m.isPresent() && m.get() % MINUTE_STEP != 0) {
            errors.add(new TimeInputError(TimeInputPart.MINUTE, TimeInputError.MINUTE_RASTER));
        }
        var zone = zone(zoneId, errors);
        if (!errors.isEmpty()) {
            return FormResult.invalid(errors);
        }
        return FormResult.valid(day.orElseThrow().atTime(h.orElseThrow(), m.orElseThrow()).atZone(zone.orElseThrow()));
    }

    /**
     * Parses the fields of a period picker. Blank fields count as zero.
     *
     * @param months the months, a whole number of zero or more.
     * @param weeks  the weeks, a whole number of zero or more; stored as seven days each.
     * @param days   the days, a whole number of zero or more.
     * @return the period; invalid if a field is no whole number of zero or more, or if the sum is zero.
     */
    public static FormResult<Period> period(String months, String weeks, String days) {
        var errors = new ArrayList<TimeInputError>();
        var m = count(months, TimeInputPart.MONTHS, TimeInputError.MONTHS_INVALID, errors);
        var w = count(weeks, TimeInputPart.WEEKS, TimeInputError.WEEKS_INVALID, errors);
        var d = count(days, TimeInputPart.DAYS, TimeInputError.DAYS_INVALID, errors);
        if (!errors.isEmpty()) {
            return FormResult.invalid(errors);
        }
        long totalDays = (long) w * PeriodParts.DAYS_PER_WEEK + d;
        if (m + totalDays == 0 || totalDays > Integer.MAX_VALUE) {
            return FormResult.invalid(List.of(new TimeInputError(TimeInputPart.PERIOD, TimeInputError.PERIOD_EMPTY)));
        }
        return FormResult.valid(new PeriodParts(m, w, d).toPeriod());
    }

    /**
     * @param value the stored timestamp; may be {@code null}.
     * @param zone  the zone the fields show; for a briefing the stored zone of the commander.
     * @return the field values in the zone; the minute is rounded down to the 5-minute raster, so the select can show
     *         it. For {@code null} the date, hour, and minute are empty and the zone is set.
     */
    public static DateTimeFields fields(OffsetDateTime value, ZoneId zone) {
        if (value == null) {
            return new DateTimeFields("", "", "", zone.getId());
        }
        var local = value.atZoneSameInstant(zone);
        var minute = local.getMinute() - local.getMinute() % MINUTE_STEP;
        return new DateTimeFields(local.toLocalDate().toString(), "%02d".formatted(local.getHour()),
                "%02d".formatted(minute), zone.getId());
    }

    /**
     * @param value the stored timestamp; may be {@code null}.
     * @param zone  the zone of the user.
     * @return the value of a {@code type="date"} field ({@code yyyy-MM-dd}) in the zone; empty for {@code null}.
     */
    public static String dateField(OffsetDateTime value, ZoneId zone) {
        return value == null ? "" : value.atZoneSameInstant(zone).toLocalDate().toString();
    }

    /**
     * @param value a local date and time in a zone.
     * @return the same instant as UTC timestamp, the form timestamps are stored in.
     */
    public static OffsetDateTime utc(ZonedDateTime value) {
        return value.toOffsetDateTime().withOffsetSameInstant(ZoneOffset.UTC);
    }

    private static Optional<LocalDate> date(String value, List<TimeInputError> errors) {
        if (value == null || value.isBlank()) {
            errors.add(new TimeInputError(TimeInputPart.DATE, TimeInputError.DATE_REQUIRED));
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(value.strip()));
        } catch (DateTimeParseException malformed) {
            errors.add(new TimeInputError(TimeInputPart.DATE, TimeInputError.DATE_INVALID));
            return Optional.empty();
        }
    }

    private static Optional<Integer> number(String value, TimeInputPart part, String required, String invalid,
                                            int max, List<TimeInputError> errors) {
        if (value == null || value.isBlank()) {
            errors.add(new TimeInputError(part, required));
            return Optional.empty();
        }
        var parsed = integer(value);
        if (parsed.isEmpty() || parsed.get() < 0 || parsed.get() > max) {
            errors.add(new TimeInputError(part, invalid));
            return Optional.empty();
        }
        return parsed;
    }

    private static int count(String value, TimeInputPart part, String invalid, List<TimeInputError> errors) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        var parsed = integer(value);
        if (parsed.isEmpty() || parsed.get() < 0) {
            errors.add(new TimeInputError(part, invalid));
            return 0;
        }
        return parsed.get();
    }

    private static Optional<Integer> integer(String value) {
        try {
            return Optional.of(Integer.parseInt(value.strip()));
        } catch (NumberFormatException malformed) {
            return Optional.empty();
        }
    }

    private static Optional<ZoneId> zone(String value, List<TimeInputError> errors) {
        if (value == null || value.isBlank()) {
            errors.add(new TimeInputError(TimeInputPart.ZONE, TimeInputError.ZONE_REQUIRED));
            return Optional.empty();
        }
        var zone = TimeZones.parse(value);
        if (zone.isEmpty()) {
            errors.add(new TimeInputError(TimeInputPart.ZONE, TimeInputError.ZONE_INVALID));
        }
        return zone;
    }
}
