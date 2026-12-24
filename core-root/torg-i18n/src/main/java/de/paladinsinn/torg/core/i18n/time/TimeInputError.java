/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

/**
 * An error of a time or period input. The code is also the key of the message in the bundle {@code torg/i18n/time} of
 * this module; {@link TimeFormats#message(TimeInputError, java.util.Locale)} and {@link UserTime#message} give the
 * text.
 *
 * @param part the part of the input.
 * @param code the error code.
 */
public record TimeInputError(TimeInputPart part, String code) {
    /** The date is missing. */
    public static final String DATE_REQUIRED = "torg.time.date.required";
    /** The date is not an ISO 8601 date ({@code yyyy-MM-dd}). */
    public static final String DATE_INVALID = "torg.time.date.invalid";
    /** The hour is missing. */
    public static final String HOUR_REQUIRED = "torg.time.hour.required";
    /** The hour is not a number from 0 to 23. */
    public static final String HOUR_INVALID = "torg.time.hour.invalid";
    /** The minute is missing. */
    public static final String MINUTE_REQUIRED = "torg.time.minute.required";
    /** The minute is not a number from 0 to 59. */
    public static final String MINUTE_INVALID = "torg.time.minute.invalid";
    /** The minute is not a multiple of five. */
    public static final String MINUTE_RASTER = "torg.time.minute.raster";
    /** The time zone is missing. */
    public static final String ZONE_REQUIRED = "torg.time.zone.required";
    /** The time zone is not a known IANA zone id. */
    public static final String ZONE_INVALID = "torg.time.zone.invalid";
    /** The months are not a whole number of zero or more. */
    public static final String MONTHS_INVALID = "torg.time.period.months.invalid";
    /** The weeks are not a whole number of zero or more. */
    public static final String WEEKS_INVALID = "torg.time.period.weeks.invalid";
    /** The days are not a whole number of zero or more. */
    public static final String DAYS_INVALID = "torg.time.period.days.invalid";
    /** Months, weeks, and days are all zero, or the period is too long. */
    public static final String PERIOD_EMPTY = "torg.time.period.empty";

    /** @return {@code true} if the error only says that a required value is missing. */
    public boolean missing() {
        return code.endsWith(".required");
    }
}
