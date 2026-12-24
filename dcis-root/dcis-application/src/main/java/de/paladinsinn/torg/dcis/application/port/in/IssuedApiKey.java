/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ApiKey;

import java.util.Objects;

/**
 * A new API key with its secret in plain text (ADR-061). The DCIS shows the secret once, right after the creation;
 * it stores only the hash. {@link #toString()} never shows the secret.
 *
 * @param key    the stored key.
 * @param secret the whole key in plain text.
 */
public record IssuedApiKey(ApiKey key, String secret) {
    /**
     * Validates the result.
     *
     * @param key    the stored key.
     * @param secret the whole key in plain text.
     */
    public IssuedApiKey {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(secret, "secret");
    }

    @Override
    public String toString() {
        return "IssuedApiKey[key=" + key + ", secret=REDACTED]";
    }
}
