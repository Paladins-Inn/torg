/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.Objects;

/**
 * The secret of an API key in plain text (ADR-061): marker, identifier, underscore, and secret, created and parsed by
 * {@link ApiKeyFormat}. The system shows it once, right after the creation, and stores only its digest and its prefix
 * (marker and identifier), which is no secret. {@link #toString()} never shows the secret.
 *
 * @param value        the whole key in plain text.
 * @param prefixLength the length of the prefix: marker and identifier.
 */
public record ApiKeySecret(String value, int prefixLength) {
    /** The text of {@link #toString()}. */
    private static final String REDACTED = "ApiKeySecret[REDACTED]";

    /**
     * Validates the key.
     *
     * @throws IllegalArgumentException if the prefix length does not fit the value.
     */
    public ApiKeySecret {
        Objects.requireNonNull(value, "value");
        if (prefixLength < 1 || prefixLength >= value.length()) {
            throw new IllegalArgumentException("The prefix length does not fit the API key.");
        }
    }

    /**
     * @return the prefix, marker and identifier: no secret; it identifies the key in lists and lookups.
     */
    public String prefix() {
        return value.substring(0, prefixLength);
    }

    @Override
    public String toString() {
        return REDACTED;
    }
}
