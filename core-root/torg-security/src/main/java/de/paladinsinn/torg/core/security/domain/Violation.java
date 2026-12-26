/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.List;

/**
 * A violated rule of the shared security function: the field, a stable code that the adapters translate, and the
 * arguments of the message.
 *
 * @param field the name of the field violating the rule.
 * @param code  the stable violation code.
 * @param args  the arguments of the message.
 */
public record Violation(String field, String code, List<Object> args) {
    /** The value is missing. */
    public static final String REQUIRED = "violation.required";
    /** The length is out of range (args min, max). */
    public static final String LENGTH = "violation.length";
    /** The value does not match the expected form. */
    public static final String PATTERN = "violation.pattern";
    /** The value is no known IANA time zone id. */
    public static final String TIME_ZONE = "violation.time-zone";
    /** The role is not in the role catalogue of the application (args the role). */
    public static final String UNKNOWN_ROLE = "violation.unknown-role";
    /** The role is not held by the profile (args the role). */
    public static final String ROLE_NOT_HELD = "violation.role-not-held";
    /** The caller removes a protected role from the own profile (args the role). */
    public static final String OWN_ROLE_PROTECTED = "violation.own-role-protected";
    /** The caller resigns a role that is not resignable (args the role). */
    public static final String RESIGN_ROLE = "violation.resign-role";
    /** The attribute is not configured (args the attribute). */
    public static final String UNKNOWN_ATTRIBUTE = "violation.unknown-attribute";
    /** The value is not one of the allowed values (args the allowed values). */
    public static final String NOT_ALLOWED = "violation.not-allowed";
    /** The referenced object does not exist. */
    public static final String UNKNOWN_REFERENCE = "violation.unknown-reference";
    /** The expiry is not in the future. */
    public static final String EXPIRY_PAST = "violation.expiry-past";
    /** The expiry lies beyond the maximum lifetime (args the maximum). */
    public static final String EXPIRY_TOO_LATE = "violation.api-key-expiry-too-late";
    /** The rate limit is out of range (args the highest rate limit). */
    public static final String RATE_LIMIT_RANGE = "violation.api-key-rate-limit";

    /**
     * Copies the arguments.
     *
     * @param field the name of the field.
     * @param code  the code.
     * @param args  the arguments; {@code null} for none.
     */
    public Violation {
        args = args == null ? List.of() : List.copyOf(args);
    }

    /**
     * @param field the field.
     * @param code  the code.
     * @param args  the message arguments.
     * @return the violation.
     */
    public static Violation of(final String field, final String code, final Object... args) {
        return new Violation(field, code, List.of(args));
    }
}
