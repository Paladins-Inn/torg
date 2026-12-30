/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

import java.io.Serial;

/**
 * A request that gave no result (ADR-071). The message names the failure only and never contains instructions, data,
 * or the answer.
 */
public class AiException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final AiFailure failure;

    /** @param failure why the request gave no result */
    public AiException(AiFailure failure) {
        this(failure, null);
    }

    /**
     * @param failure why the request gave no result
     * @param cause   the error of the client, or {@code null}
     */
    public AiException(AiFailure failure, Throwable cause) {
        super("AI request failed: " + failure.tag(), cause);
        this.failure = failure;
    }

    /** @return why the request gave no result */
    public AiFailure failure() {
        return failure;
    }
}
