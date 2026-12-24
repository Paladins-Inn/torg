/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

/** A timestamp of the REST API is no ISO 8601 date and time in UTC with the suffix {@code Z} (ADR-059). */
public class InvalidTimestampException extends RuntimeException {
    private final String field;

    public InvalidTimestampException(final String field, final String value) {
        super("The value '" + value + "' of " + field + " is no ISO 8601 date and time in UTC, for example "
                + "2026-12-24T00:00:00Z.");
        this.field = field;
    }

    /** @return the field of the timestamp, {@code start} or {@code end}. */
    public String field() {
        return field;
    }
}
