/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import gg.jte.TemplateOutput;

/**
 * JTE output of the Markdown source of a message (step 2 of the template pipeline, ADR-055). The template text is
 * trusted and written as it is. Every value, whatever its type, is escaped: each ASCII punctuation character gets a
 * backslash, so {@code **}, {@code <}, {@code [}, and {@code @} stay text; line breaks and other whitespace become one
 * space, and control characters are removed, so a value cannot start a new block. {@code $unsafe} is escaped as well.
 * <p>
 * Localised texts ({@code t.localize(...)}) are trusted source; their arguments arrive here as values and are escaped
 * in the same way. A value inside a code span or code block is not supported, because CommonMark does not unescape
 * there.
 */
public final class MarkdownEscapingOutput implements TemplateOutput {
    private static final int CAPACITY_MARGIN = 16;
    private final StringBuilder target = new StringBuilder();

    @Override
    public void writeContent(String value) {
        target.append(value);
    }

    @Override
    public void writeContent(String value, int beginIndex, int endIndex) {
        target.append(value, beginIndex, endIndex);
    }

    @Override
    public void writeUserContent(String value) {
        if (value != null) {
            target.append(escape(value));
        }
    }

    @Override
    public void writeUserContent(Enum<?> value) {
        if (value != null) {
            writeUserContent(value.name());
        }
    }

    @Override
    public void writeUserContent(boolean value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUserContent(byte value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUserContent(short value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUserContent(int value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUserContent(long value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUserContent(float value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUserContent(double value) {
        writeUserContent(String.valueOf(value));
    }

    @Override
    public void writeUnsafeContent(String value) {
        writeUserContent(value);
    }

    @Override
    public String toString() {
        return target.toString();
    }

    /** @return the value escaped for CommonMark text */
    public static String escape(String value) {
        var escaped = new StringBuilder(value.length() + CAPACITY_MARGIN);
        var space = false;
        for (var i = 0; i < value.length(); i++) {
            var c = value.charAt(i);
            if (Character.isWhitespace(c)) {
                space = true;
                continue;
            }
            if (Character.isISOControl(c)) {
                continue;
            }
            if (space) {
                escaped.append(' ');
                space = false;
            }
            if (isAsciiPunctuation(c)) {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        if (space) {
            escaped.append(' ');
        }
        return escaped.toString();
    }

    /** @return whether the character is ASCII punctuation in the sense of CommonMark */
    static boolean isAsciiPunctuation(char c) {
        return c >= '!' && c <= '/' || c >= ':' && c <= '@' || c >= '[' && c <= '`' || c >= '{' && c <= '~';
    }
}
