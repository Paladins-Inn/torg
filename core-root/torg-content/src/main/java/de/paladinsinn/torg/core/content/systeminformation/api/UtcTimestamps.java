/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** The timestamps of the REST API of the system information: ISO 8601 in UTC with seconds and the suffix {@code Z}. */
public final class UtcTimestamps {
    private UtcTimestamps() {
    }

    /**
     * @param value a timestamp, may be {@code null}.
     * @return the timestamp in UTC with seconds and the suffix {@code Z}, for example {@code 2026-12-24T00:00:00Z};
     * {@code null} for {@code null}.
     */
    public static String format(final OffsetDateTime value) {
        return value == null ? null
                : DateTimeFormatter.ISO_INSTANT.format(value.toInstant().truncatedTo(ChronoUnit.SECONDS));
    }

    /**
     * @param field the name of the field, for the error.
     * @param value an ISO 8601 date and time in UTC with the suffix {@code Z}, may be {@code null}.
     * @return the timestamp in UTC; {@code null} for an absent or blank value.
     * @throws InvalidTimestampException if the value is no such timestamp.
     */
    public static OffsetDateTime parse(final String field, final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!value.endsWith("Z")) {
            throw new InvalidTimestampException(field, value);
        }
        try {
            return OffsetDateTime.ofInstant(Instant.parse(value), ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            throw new InvalidTimestampException(field, value);
        }
    }
}
