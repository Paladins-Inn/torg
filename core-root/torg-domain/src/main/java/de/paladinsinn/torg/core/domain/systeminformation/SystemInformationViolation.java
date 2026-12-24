/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

/**
 * A rule violation of a system information (ADR-059).
 *
 * @param field   the field, for example {@code texts.en}, {@code start}, or {@code end}.
 * @param code    the language-neutral violation code, for example {@code violation.required}.
 * @param message an English explanation for logs and API clients.
 */
public record SystemInformationViolation(String field, String code, String message) {
    /** A required value is missing or blank. */
    public static final String REQUIRED = "violation.required";
    /** A text is longer than the policy allows. */
    public static final String LENGTH = "violation.length";
    /** A text has a language that is not configured. */
    public static final String UNKNOWN_LANGUAGE = "violation.unknown-language";
    /** The end is not after the start. */
    public static final String PERIOD = "violation.period";
    /** A timestamp is not an ISO 8601 date and time in UTC. */
    public static final String DATE_TIME = "violation.date-time";
}
