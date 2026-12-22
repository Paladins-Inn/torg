/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Converts between the values of the date and date-time fields of the forms and the stored timestamps. The fields
 * show and send local time without zone; the zone is the one the pages render in ({@code torg.i18n.time-zone}).
 * Stored values are always UTC based instants.
 *
 * <p>The instance methods use the configured zone of the UI; the static methods take the zone as argument.</p>
 */
@Component
@RequiredArgsConstructor
public class FormDates {
    /** The format of a {@code datetime-local} field. */
    private static final int NANOS_PER_MILLI = 1_000_000;
    private static final DateTimeFormatter FIELD = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final TorgI18nProperties properties;

    /**
     * @param value the value of a date-time field.
     * @return the timestamp; empty if the value is blank or not a date and time.
     */
    public Optional<OffsetDateTime> parse(final String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(parse(value, properties.getTimeZone()));
        } catch (DateTimeParseException invalid) {
            return Optional.empty();
        }
    }

    /**
     * @return the time zone the UI shows dates in.
     */
    public ZoneId zone() {
        return properties.getTimeZone();
    }

    /**
     * @param value the timestamp.
     * @return the value for a date-time field; empty for {@code null}.
     */
    public String format(final OffsetDateTime value) {
        return format(value, properties.getTimeZone());
    }

    /**
     * @param value the stored value; may be {@code null}.
     * @param zone  the zone of the pages.
     * @return the value for a {@code datetime-local} field; empty for {@code null}.
     */
    public static String format(final OffsetDateTime value, final ZoneId zone) {
        return value == null ? "" : FIELD.format(value.atZoneSameInstant(zone));
    }

    /**
     * @param value the value of a {@code datetime-local} field.
     * @param zone  the zone of the pages.
     * @return the instant.
     * @throws DateTimeParseException if the value is not a date and time of the field format.
     */
    public static OffsetDateTime parse(final String value, final ZoneId zone) {
        return LocalDateTime.parse(value.strip(), FIELD).atZone(zone).toOffsetDateTime();
    }

    /**
     * @param value the value of a {@code date} field.
     * @param zone  the zone of the pages.
     * @param end   {@code true} for the last millisecond of the day, {@code false} for its start.
     * @return the instant; {@code null} for a blank or malformed value, which shows no filter.
     */
    public static OffsetDateTime day(final String value, final ZoneId zone, final boolean end) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            LocalDate day = LocalDate.parse(value.strip());
            return end
                    ? day.plusDays(1).atStartOfDay(zone).minusNanos(NANOS_PER_MILLI).toOffsetDateTime()
                    : day.atStartOfDay(zone).toOffsetDateTime();
        } catch (DateTimeParseException malformed) {
            return null;
        }
    }

    /**
     * @param value the stored bound of a filter; may be {@code null}.
     * @param zone  the zone of the pages.
     * @return the value for a {@code date} field; {@code null} for none.
     */
    public static String dayOf(final OffsetDateTime value, final ZoneId zone) {
        return value == null ? null : value.atZoneSameInstant(zone).toLocalDate().toString();
    }
}
