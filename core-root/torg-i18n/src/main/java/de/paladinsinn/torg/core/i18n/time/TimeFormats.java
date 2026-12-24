/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import java.text.MessageFormat;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Localised display of dates, date-times, and periods (ADR-044). Every method takes the zone and the language as
 * arguments; {@link UserTime} supplies those of the current request. The texts of periods and errors come from the
 * bundle {@code torg/i18n/time} of this module (en-GB, de, es, fr).
 */
public final class TimeFormats {
    /** The base name of the bundle with the texts of periods and errors. */
    public static final String BUNDLE = "torg/i18n/time";

    private static final ResourceBundle.Control NO_FALLBACK =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private TimeFormats() {
    }

    /**
     * @param value  the timestamp; may be {@code null}.
     * @param zone   the zone to show.
     * @param locale the language.
     * @return the date in {@link FormatStyle#MEDIUM}, for example {@code 15 Dec 2026} or {@code 15.12.2026}; empty for
     *         {@code null}.
     */
    public static String date(OffsetDateTime value, ZoneId zone, Locale locale) {
        return value == null ? "" : date(value.toInstant(), zone, locale);
    }

    /** Like {@link #date(OffsetDateTime, ZoneId, Locale)} for an {@link Instant}. */
    public static String date(Instant value, ZoneId zone, Locale locale) {
        return value == null ? ""
                : DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(value.atZone(zone));
    }

    /**
     * @param value  the timestamp; may be {@code null}.
     * @param zone   the zone to show.
     * @param locale the language.
     * @return the date in {@link FormatStyle#MEDIUM}, the time in {@link FormatStyle#SHORT}, and the abbreviation of the
     *         zone, for example {@code 15 Dec 2026, 00:30 CET} or {@code 15.12.2026, 00:30 MEZ}; empty for {@code null}.
     */
    public static String dateTime(OffsetDateTime value, ZoneId zone, Locale locale) {
        return value == null ? "" : dateTime(value.toInstant(), zone, locale);
    }

    /** Like {@link #dateTime(OffsetDateTime, ZoneId, Locale)} for an {@link Instant}. */
    public static String dateTime(Instant value, ZoneId zone, Locale locale) {
        if (value == null) {
            return "";
        }
        return new DateTimeFormatterBuilder()
                .appendLocalized(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .appendLiteral(' ')
                .appendZoneText(TextStyle.SHORT)
                .toFormatter(locale)
                .format(value.atZone(zone));
    }

    /**
     * @param period the period; may be {@code null}.
     * @param locale the language.
     * @return the months, weeks, and days that are not zero, for example {@code 3 months, 2 weeks} or
     *         {@code 3 Monate, 2 Wochen}; years count as twelve months. An empty period shows as zero days; empty for
     *         {@code null}.
     */
    public static String period(Period period, Locale locale) {
        if (period == null) {
            return "";
        }
        var parts = PeriodParts.of(period);
        var texts = new ArrayList<String>();
        add(texts, "torg.time.period.months", parts.months(), locale);
        add(texts, "torg.time.period.weeks", parts.weeks(), locale);
        add(texts, "torg.time.period.days", parts.days(), locale);
        if (texts.isEmpty()) {
            texts.add(count("torg.time.period.days", 0, locale));
        }
        return String.join(", ", texts);
    }

    /**
     * @param error  the error of a form input.
     * @param locale the language.
     * @return the message of the error; the code itself if the bundle lacks it.
     */
    public static String message(TimeInputError error, Locale locale) {
        return text(error.code(), locale);
    }

    private static void add(ArrayList<String> texts, String key, int value, Locale locale) {
        if (value != 0) {
            texts.add(count(key, value, locale));
        }
    }

    private static String count(String key, int value, Locale locale) {
        return new MessageFormat(text(key, locale), locale).format(new Object[] {value});
    }

    private static String text(String key, Locale locale) {
        try {
            return ResourceBundle.getBundle(BUNDLE, locale, TimeFormats.class.getClassLoader(), NO_FALLBACK)
                    .getString(key);
        } catch (MissingResourceException missing) {
            return key;
        }
    }
}
