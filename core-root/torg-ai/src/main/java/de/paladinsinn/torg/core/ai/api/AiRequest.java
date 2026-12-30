/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * One request to the model (ADR-071). The instructions come from the code of the application; the data is untrusted
 * and goes to the model apart from them, so the model treats it as data.
 *
 * @param purpose         the purpose, the tag of the metrics: lower case letters, digits, and hyphens, at most 40
 *                        characters, starting with a letter
 * @param instructions    what the model shall do
 * @param data            what the model works with; MAY be empty
 * @param outputType      the Java type of the answer; its JSON schema is the output format
 * @param effort          the effort, or {@code null} for the configured default
 * @param maxOutputTokens the output limit, or {@code null} for the configured default
 * @param <T>             the output type
 */
public record AiRequest<T>(String purpose, String instructions, String data, Class<T> outputType, AiEffort effort,
                           Integer maxOutputTokens) {
    private static final Pattern PURPOSE = Pattern.compile("[a-z][a-z0-9-]{0,39}");

    /**
     * @throws NullPointerException     if the purpose, the instructions, the data, or the output type is missing
     * @throws IllegalArgumentException if the purpose does not match its pattern, the instructions are blank, or the
     *                                  output limit is not positive
     */
    public AiRequest {
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(instructions, "instructions");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(outputType, "outputType");
        if (!PURPOSE.matcher(purpose).matches()) {
            throw new IllegalArgumentException("purpose must match " + PURPOSE.pattern());
        }
        if (instructions.isBlank()) {
            throw new IllegalArgumentException("instructions must not be blank");
        }
        if (maxOutputTokens != null && maxOutputTokens < 1) {
            throw new IllegalArgumentException("maxOutputTokens must be positive");
        }
    }

    /**
     * A request with the configured effort and output limit.
     *
     * @param purpose      the purpose
     * @param instructions what the model shall do
     * @param data         what the model works with
     * @param outputType   the Java type of the answer
     * @param <T>          the output type
     * @return the request
     */
    public static <T> AiRequest<T> of(String purpose, String instructions, String data, Class<T> outputType) {
        return new AiRequest<>(purpose, instructions, data, outputType, null, null);
    }

    /**
     * @param newEffort the effort, or {@code null} for the configured default
     * @return a copy with the effort
     */
    public AiRequest<T> withEffort(AiEffort newEffort) {
        return new AiRequest<>(purpose, instructions, data, outputType, newEffort, maxOutputTokens);
    }

    /**
     * @param newMaxOutputTokens the output limit, or {@code null} for the configured default
     * @return a copy with the output limit
     */
    public AiRequest<T> withMaxOutputTokens(Integer newMaxOutputTokens) {
        return new AiRequest<>(purpose, instructions, data, outputType, effort, newMaxOutputTokens);
    }

    /** @return the length of the instructions and the data together */
    public int inputCharacters() {
        return instructions.length() + data.length();
    }

    /** Leaves out the instructions and the data, which MUST NOT reach a log. */
    @Override
    public String toString() {
        return "AiRequest[purpose=" + purpose + ", outputType=" + outputType.getName() + ", effort=" + effort
                + ", maxOutputTokens=" + maxOutputTokens + ", inputCharacters=" + inputCharacters() + "]";
    }
}
