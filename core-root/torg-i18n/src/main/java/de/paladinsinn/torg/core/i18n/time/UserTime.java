/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;

/**
 * The time functions of the web UI in the time zone and the language of the current user (ADR-044), for controllers
 * and JTE templates ({@code ${time.dateTime(value)}}). The zone comes from the {@link TimeZoneResolver} of the current
 * request, the language from the {@link LocaleContextHolder}. Outside a request the default zone
 * {@code torg.i18n.time-zone} applies. REST APIs MUST NOT use this class: they always use UTC.
 *
 * <p>{@link #withZone(ZoneId, Locale)} gives an instance with a fixed zone and language, for example for a
 * notification that a worker thread renders for its recipient.</p>
 */
public class UserTime {
    private final TimeZoneResolver resolver;
    private final TorgI18nProperties properties;
    private final Clock clock;
    /** The fixed zone; {@code null} means the zone of the current request. */
    private final ZoneId fixedZone;
    /** The fixed language; {@code null} means the language of the current request. */
    private final Locale fixedLocale;

    /**
     * @param resolver   the resolver of the zone of a request.
     * @param properties the configuration with the default zone.
     * @param clock      the clock of today and of the offsets in the zone select.
     */
    public UserTime(TimeZoneResolver resolver, TorgI18nProperties properties, Clock clock) {
        this(resolver, properties, clock, null, null);
    }

    private UserTime(TimeZoneResolver resolver, TorgI18nProperties properties, Clock clock, ZoneId fixedZone,
                     Locale fixedLocale) {
        this.resolver = resolver;
        this.properties = properties;
        this.clock = clock;
        this.fixedZone = fixedZone;
        this.fixedLocale = fixedLocale;
    }

    /**
     * @param zone   the zone; {@code null} means the zone of the current request.
     * @param locale the language; {@code null} means the language of the current request.
     * @return an instance with this zone and language, independent of the current request and thread.
     */
    public UserTime withZone(ZoneId zone, Locale locale) {
        return new UserTime(resolver, properties, clock, zone, locale);
    }

    /** @return the zone of the user: the fixed zone, else that of the current request, else the default zone. */
    public ZoneId zone() {
        if (fixedZone != null) {
            return fixedZone;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return resolver.resolveTimeZone(attributes.getRequest());
        }
        return properties.getTimeZone();
    }

    /** @return the IANA id of {@link #zone()}, for example to preselect the zone select. */
    public String zoneId() {
        return zone().getId();
    }

    /** @return the language: the fixed one, else that of the current request. */
    public Locale locale() {
        return fixedLocale != null ? fixedLocale : LocaleContextHolder.getLocale();
    }

    /** @return today in the zone of the user. */
    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone()));
    }

    /** @return the date of the timestamp in the zone of the user; see {@link TimeFormats#date}. */
    public String date(OffsetDateTime value) {
        return TimeFormats.date(value, zone(), locale());
    }

    /** @return the date of the instant in the zone of the user; see {@link TimeFormats#date}. */
    public String date(Instant value) {
        return TimeFormats.date(value, zone(), locale());
    }

    /** @return the date and time with zone abbreviation in the zone of the user; see {@link TimeFormats#dateTime}. */
    public String dateTime(OffsetDateTime value) {
        return TimeFormats.dateTime(value, zone(), locale());
    }

    /** @return the date and time with zone abbreviation in the zone of the user; see {@link TimeFormats#dateTime}. */
    public String dateTime(Instant value) {
        return TimeFormats.dateTime(value, zone(), locale());
    }

    /**
     * @return the date and time with zone abbreviation in the given zone, for example a briefing in the zone of its
     *         commander; see {@link TimeFormats#dateTime}.
     */
    public String dateTime(OffsetDateTime value, ZoneId zone) {
        return TimeFormats.dateTime(value, zone, locale());
    }

    /** @return the localised period, for example {@code 3 months, 2 weeks}; see {@link TimeFormats#period}. */
    public String period(Period period) {
        return TimeFormats.period(period, locale());
    }

    /** @return the localised message of a form error. */
    public String message(TimeInputError error) {
        return TimeFormats.message(error, locale());
    }

    /** @return the value of a {@code type="date"} field in the zone of the user; see {@link TimeForms#dateField}. */
    public String dateField(OffsetDateTime value) {
        return TimeForms.dateField(value, zone());
    }

    /** @return the field values of a date and time input in the zone of the user; see {@link TimeForms#fields}. */
    public DateTimeFields fields(OffsetDateTime value) {
        return TimeForms.fields(value, zone());
    }

    /** @return the field values of a date and time input in the given zone; see {@link TimeForms#fields}. */
    public DateTimeFields fields(OffsetDateTime value, ZoneId zone) {
        return TimeForms.fields(value, zone);
    }

    /** @return the start (00:00) of the day in the zone of the user; see {@link TimeForms#startOfDay}. */
    public FormResult<OffsetDateTime> startOfDay(String date) {
        return TimeForms.startOfDay(date, zone());
    }

    /** @return the end (23:59:59) of the day in the zone of the user; see {@link TimeForms#endOfDay}. */
    public FormResult<OffsetDateTime> endOfDay(String date) {
        return TimeForms.endOfDay(date, zone());
    }

    /** @return the date and time of the inputs; see {@link TimeForms#dateTime}. */
    public FormResult<ZonedDateTime> parseDateTime(String date, String hour, String minute, String zoneId) {
        return TimeForms.dateTime(date, hour, minute, zoneId);
    }

    /** @return the period of the inputs; see {@link TimeForms#period}. */
    public FormResult<Period> parsePeriod(String months, String weeks, String days) {
        return TimeForms.period(months, weeks, days);
    }

    /**
     * @return the options of the time zone select with the offsets of now, labelled in the language of the user; the
     *         zone of the user is always included.
     */
    public List<TimeZoneOption> zoneOptions() {
        return TimeZones.options(clock.instant(), locale(), zone());
    }
}
