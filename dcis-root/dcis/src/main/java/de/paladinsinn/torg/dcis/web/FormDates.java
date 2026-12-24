/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * The time functions of the DCIS web UI in the time zone of the user (ADR-044): the zone comes from {@link UserTime} of
 * {@code torg-i18n}, that is the zone of the user profile, else of the browser, else UTC. The forms use {@link #time()}:
 * date fields ({@code type="date"}) for every date, and date, hour, minute, and zone for the date of a briefing.
 * Stored values are always UTC based instants.
 */
@Component
public class FormDates {
    private static final int NANOS_PER_MILLI = 1_000_000;

    private final UserTime time;

    /**
     * @param time the time functions of {@code torg-i18n} in the zone of the current request.
     */
    @Autowired
    public FormDates(final UserTime time) {
        this.time = time;
    }

    // Explicit constructor: it keeps the configured default zone torg.i18n.time-zone (tests, older callers).
    public FormDates(final TorgI18nProperties properties) {
        this(configured(properties));
    }

    /**
     * @param properties the configuration of {@code torg-i18n}.
     * @return time functions that always use the default zone {@code torg.i18n.time-zone}, read at every call, and the
     *         system clock; for code without a request, for example tests.
     */
    public static UserTime configured(final TorgI18nProperties properties) {
        return new UserTime(request -> properties.getTimeZone(), properties, Clock.systemUTC());
    }

    /**
     * @return the time functions in the zone and the language of the user.
     */
    public UserTime time() {
        return time;
    }

    /**
     * @return the time zone of the user, the zone the UI shows dates in.
     */
    public ZoneId zone() {
        return time.zone();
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
}
