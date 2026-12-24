/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

/**
 * The values of the fields of a date and time input: a {@code type="date"} field, an hour select, a minute select in the
 * 5-minute raster, and a time zone select.
 *
 * @param date   the date as {@code yyyy-MM-dd}; empty for no value.
 * @param hour   the hour as {@code 00} to {@code 23}; empty for no value.
 * @param minute the minute as {@code 00}, {@code 05}, ... {@code 55}; empty for no value.
 * @param zone   the IANA zone id; never empty.
 */
public record DateTimeFields(String date, String hour, String minute, String zone) {
}
