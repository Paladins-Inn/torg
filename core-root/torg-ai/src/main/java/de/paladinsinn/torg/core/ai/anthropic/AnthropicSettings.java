/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiEffort;

import java.time.Duration;
import java.util.Objects;

/**
 * The settings of the Anthropic adapter (ADR-071).
 *
 * @param apiKey              the API key
 * @param baseUrl             the base URL of the API
 * @param model               the model
 * @param effort              the default effort
 * @param maxOutputTokens     the default output limit
 * @param timeout             the time limit of one request
 * @param maxRetries          the retries of the client
 * @param maxInputCharacters  the limit of instructions and data together
 * @param maxConcurrent       the requests at the same time
 * @param maxRequestsPerHour  the requests in a sliding hour
 */
public record AnthropicSettings(String apiKey, String baseUrl, String model, AiEffort effort, int maxOutputTokens,
                                Duration timeout, int maxRetries, int maxInputCharacters, int maxConcurrent,
                                int maxRequestsPerHour) {
    /**
     * @throws NullPointerException     if a text, the effort, or the timeout is missing
     * @throws IllegalArgumentException if a text is blank, the timeout is not positive, or a limit is out of range
     */
    public AnthropicSettings {
        requireText(apiKey, "apiKey");
        requireText(baseUrl, "baseUrl");
        requireText(model, "model");
        Objects.requireNonNull(effort, "effort");
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries must not be negative");
        }
        if (maxOutputTokens < 1 || maxInputCharacters < 1 || maxConcurrent < 1 || maxRequestsPerHour < 1) {
            throw new IllegalArgumentException("limits must be positive");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    /** Leaves out the API key. */
    @Override
    public String toString() {
        return "AnthropicSettings[baseUrl=" + baseUrl + ", model=" + model + ", effort=" + effort
                + ", maxOutputTokens=" + maxOutputTokens + ", timeout=" + timeout + ", maxRetries=" + maxRetries
                + ", maxInputCharacters=" + maxInputCharacters + ", maxConcurrent=" + maxConcurrent
                + ", maxRequestsPerHour=" + maxRequestsPerHour + "]";
    }
}
