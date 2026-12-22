/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** Checks of text arguments shared by the records of the API. */
final class Texts {
    private Texts() {
    }

    /** @return the value; it must not be {@code null} or blank */
    static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    /** @return the value; it must consist of decimal digits (a Discord snowflake id) */
    static String requireSnowflake(String value, String name) {
        if (value == null || value.isEmpty() || !value.chars().allMatch(c -> c >= '0' && c <= '9')) {
            throw new IllegalArgumentException(name + " must be a Discord id");
        }
        return value;
    }

    /** @return the value; it must not contain a control character such as a carriage return or a line feed */
    static String requireNoControl(String value, String name) {
        if (value != null && value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(name + " must not contain control characters");
        }
        return value;
    }
}
