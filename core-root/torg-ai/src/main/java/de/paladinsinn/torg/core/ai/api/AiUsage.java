/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

/**
 * The tokens of one request (ADR-071).
 *
 * @param inputTokens      the input tokens outside the prompt cache
 * @param outputTokens     the output tokens
 * @param cacheReadTokens  the input tokens read from the prompt cache
 * @param cacheWriteTokens the input tokens written to the prompt cache
 */
public record AiUsage(long inputTokens, long outputTokens, long cacheReadTokens, long cacheWriteTokens) {
    /** No tokens. */
    public static final AiUsage NONE = new AiUsage(0, 0, 0, 0);

    /** @throws IllegalArgumentException if a count is negative */
    public AiUsage {
        if (inputTokens < 0 || outputTokens < 0 || cacheReadTokens < 0 || cacheWriteTokens < 0) {
            throw new IllegalArgumentException("token counts must not be negative");
        }
    }
}
