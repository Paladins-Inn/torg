/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiUsage;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * The metrics of ADR-071: the timer {@code torg.ai.requests} and the counter {@code torg.ai.tokens}. The tags hold no
 * content.
 */
final class AiMetrics {
    static final String REQUESTS = "torg.ai.requests";
    static final String TOKENS = "torg.ai.tokens";
    static final String SUCCESS = "success";

    private final MeterRegistry registry;
    private final String model;

    AiMetrics(MeterRegistry registry, String model) {
        this.registry = registry;
        this.model = model;
    }

    Timer.Sample start() {
        return Timer.start(registry);
    }

    void request(Timer.Sample sample, String purpose, String outcome) {
        sample.stop(Timer.builder(REQUESTS)
                .description("Requests to the AI provider")
                .tag("purpose", purpose)
                .tag("outcome", outcome)
                .tag("model", model)
                .publishPercentileHistogram()
                .register(registry));
    }

    void tokens(String purpose, AiUsage usage) {
        count(purpose, "input", usage.inputTokens());
        count(purpose, "output", usage.outputTokens());
        count(purpose, "cache-read", usage.cacheReadTokens());
        count(purpose, "cache-write", usage.cacheWriteTokens());
    }

    private void count(String purpose, String type, long tokens) {
        Counter.builder(TOKENS)
                .description("Tokens of the requests to the AI provider")
                .baseUnit("tokens")
                .tag("type", type)
                .tag("purpose", purpose)
                .tag("model", model)
                .register(registry)
                .increment(tokens);
    }
}
