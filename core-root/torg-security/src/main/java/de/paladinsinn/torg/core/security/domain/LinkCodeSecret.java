/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The one-time link code in plain text (ADR-064): {@value #LENGTH} characters of an alphabet without characters that
 * are easy to confuse ({@code 0}, {@code O}, {@code 1}, {@code I}). The user types it, so the parser takes it in any
 * case and with blanks around it. {@link #toString()} never shows the code.
 *
 * @param value the code in upper case.
 */
public record LinkCodeSecret(String value) {
    /** The number of characters of a code. */
    public static final int LENGTH = 8;
    /** The characters of a code. */
    public static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern FORM = Pattern.compile("[" + ALPHABET + "]{" + LENGTH + "}");

    /**
     * Validates the code.
     *
     * @throws IllegalArgumentException if the value is no code.
     */
    public LinkCodeSecret {
        if (value == null || !FORM.matcher(value).matches()) {
            throw new IllegalArgumentException("The value is no link code.");
        }
    }

    /**
     * @param random a cryptographically strong generator.
     * @return a new code.
     */
    public static LinkCodeSecret generate(final SecureRandom random) {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return new LinkCodeSecret(code.toString());
    }

    /**
     * @param presented the text that the user sent; may be {@code null}.
     * @return the code; empty if the text is no code.
     */
    public static Optional<LinkCodeSecret> parse(final String presented) {
        if (presented == null) {
            return Optional.empty();
        }
        String normalized = presented.strip().toUpperCase(Locale.ROOT);
        return FORM.matcher(normalized).matches() ? Optional.of(new LinkCodeSecret(normalized)) : Optional.empty();
    }

    @Override
    public String toString() {
        return "LinkCodeSecret[REDACTED]";
    }
}
