/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import com.anthropic.errors.AnthropicServiceException;
import de.paladinsinn.torg.core.ai.api.AiFailure;

import java.io.InterruptedIOException;

/** Maps an error of the Anthropic client to an {@link AiFailure} (ADR-071). */
final class FailureClassifier {
    private static final int REQUEST_TIMEOUT = 408;
    private static final int TOO_MANY_REQUESTS = 429;
    private static final int SERVER_ERROR = 500;
    private static final int GATEWAY_TIMEOUT = 504;

    private FailureClassifier() {
    }

    static AiFailure classify(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof AnthropicServiceException service) {
                return byStatus(service.statusCode());
            }
            if (cause instanceof InterruptedIOException) {
                return AiFailure.TIMEOUT;
            }
        }
        return AiFailure.UNAVAILABLE;
    }

    private static AiFailure byStatus(int status) {
        if (status == REQUEST_TIMEOUT || status == GATEWAY_TIMEOUT) {
            return AiFailure.TIMEOUT;
        }
        if (status == TOO_MANY_REQUESTS) {
            return AiFailure.RATE_LIMITED;
        }
        if (status >= SERVER_ERROR) {
            return AiFailure.UNAVAILABLE;
        }
        return AiFailure.REJECTED;
    }
}
