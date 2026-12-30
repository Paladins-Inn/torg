/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

/**
 * Generates a structured text with a large language model (ADR-071). The call blocks until the answer is complete.
 * The result is a proposal: the caller checks it before it shows or stores it.
 */
@FunctionalInterface
public interface AiTextGenerator {
    /**
     * Sends the request to the model and reads the answer into the output type of the request.
     *
     * @param request the request
     * @param <T>     the output type
     * @return the value with the token usage
     * @throws AiException if the request is refused, fails, or the answer is not usable
     */
    <T> AiResult<T> generate(AiRequest<T> request);
}
