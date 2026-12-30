/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.autoconfigure;

import de.paladinsinn.torg.core.ai.anthropic.AnthropicSettings;
import de.paladinsinn.torg.core.ai.api.AiEffort;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The properties {@code torg.ai.*} of ADR-071.
 *
 * @param apiKey             the API key; missing or empty: no {@code AiTextGenerator}
 * @param baseUrl            the base URL of the API
 * @param model              the model
 * @param effort             the default effort
 * @param maxOutputTokens    the default output limit
 * @param timeout            the time limit of one request, retries excluded
 * @param maxRetries         the retries of the client
 * @param maxInputCharacters the limit of instructions and data together
 * @param maxConcurrent      the requests of one replica at the same time
 * @param maxRequestsPerHour the requests of one replica in a sliding hour
 */
@ConfigurationProperties("torg.ai")
public record TorgAiProperties(
        @DefaultValue("") String apiKey,
        @DefaultValue("https://api.anthropic.com") String baseUrl,
        @DefaultValue("claude-opus-5-5") String model,
        @DefaultValue("medium") AiEffort effort,
        @DefaultValue("16000") int maxOutputTokens,
        @DefaultValue("PT120S") Duration timeout,
        @DefaultValue("1") int maxRetries,
        @DefaultValue("100000") int maxInputCharacters,
        @DefaultValue("2") int maxConcurrent,
        @DefaultValue("60") int maxRequestsPerHour) {

    /** @return the settings of the Anthropic adapter */
    public AnthropicSettings toSettings() {
        return new AnthropicSettings(apiKey, baseUrl, model, effort, maxOutputTokens, timeout, maxRetries,
                maxInputCharacters, maxConcurrent, maxRequestsPerHour);
    }

    /** Leaves out the API key. */
    @Override
    public String toString() {
        return "TorgAiProperties[apiKey=" + (apiKey.isBlank() ? "" : "***") + ", baseUrl=" + baseUrl + ", model="
                + model + ", effort=" + effort + ", maxOutputTokens=" + maxOutputTokens + ", timeout=" + timeout
                + ", maxRetries=" + maxRetries + ", maxInputCharacters=" + maxInputCharacters + ", maxConcurrent="
                + maxConcurrent + ", maxRequestsPerHour=" + maxRequestsPerHour + "]";
    }
}
