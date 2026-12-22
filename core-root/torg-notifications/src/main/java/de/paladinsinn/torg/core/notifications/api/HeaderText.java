/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * Cleans a value for a header field, such as an email subject, a display name, or an embed title: no control
 * character, no carriage return, and no line feed; whitespace collapsed; length limited (ADR-055).
 */
public final class HeaderText {
    private HeaderText() {
    }

    /**
     * @param value     the raw value, may be {@code null}
     * @param maxLength the maximum number of characters, at least 1
     * @return the cleaned value, empty for {@code null}; a cut value ends with an ellipsis
     */
    public static String clean(String value, int maxLength) {
        if (maxLength < 1) {
            throw new IllegalArgumentException("maxLength must be positive");
        }
        if (value == null) {
            return "";
        }
        var cleaned = new StringBuilder(value.length());
        value.codePoints().forEach(codePoint -> cleaned.appendCodePoint(
                Character.isISOControl(codePoint) || Character.isWhitespace(codePoint)
                        || Character.getType(codePoint) == Character.FORMAT ? ' ' : codePoint));
        var collapsed = cleaned.toString().replaceAll(" {2,}", " ").strip();
        if (collapsed.codePointCount(0, collapsed.length()) <= maxLength) {
            return collapsed;
        }
        var end = collapsed.offsetByCodePoints(0, maxLength - 1);
        return collapsed.substring(0, end).strip() + "…";
    }
}
