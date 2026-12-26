/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.ApiKey;

/**
 * A new API key and its secret in plain text, which the system shows once and never again.
 *
 * @param key    the stored key.
 * @param secret the whole key in plain text.
 */
public record IssuedApiKey(ApiKey key, String secret) {
    @Override
    public String toString() {
        return "IssuedApiKey[key=" + key + ", secret=REDACTED]";
    }
}
