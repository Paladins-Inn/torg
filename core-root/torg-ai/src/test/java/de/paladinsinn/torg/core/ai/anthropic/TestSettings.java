/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiEffort;

import java.time.Duration;

/** Settings for the tests; the API key is synthetic. */
final class TestSettings {
    static final String KEY = "sk-ant-test-synthetic";

    private TestSettings() {
    }

    static AnthropicSettings of(String baseUrl, Duration timeout, int maxRetries, int maxInputCharacters,
                                int maxConcurrent, int maxRequestsPerHour) {
        return new AnthropicSettings(KEY, baseUrl, "claude-opus-5-5", AiEffort.MEDIUM, 16000, timeout, maxRetries,
                maxInputCharacters, maxConcurrent, maxRequestsPerHour);
    }

    static AnthropicSettings of(String baseUrl) {
        return of(baseUrl, Duration.ofSeconds(10), 0, 100_000, 2, 60);
    }
}
