/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

import java.util.Objects;

/**
 * The answer of the model, read into the output type (ADR-071).
 *
 * @param value the value
 * @param usage the tokens of the request
 * @param model the model that the request named
 * @param <T>   the output type
 */
public record AiResult<T>(T value, AiUsage usage, String model) {
    /** @throws NullPointerException if a component is missing */
    public AiResult {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(usage, "usage");
        Objects.requireNonNull(model, "model");
    }

    /** Leaves out the value, which MUST NOT reach a log. */
    @Override
    public String toString() {
        return "AiResult[valueType=" + value.getClass().getName() + ", usage=" + usage + ", model=" + model + "]";
    }
}
