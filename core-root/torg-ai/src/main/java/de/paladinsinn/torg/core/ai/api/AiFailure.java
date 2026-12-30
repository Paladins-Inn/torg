/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

import java.util.Locale;

/** Why a request gave no result (ADR-071). */
public enum AiFailure {
    /** The provider did not answer in time. */
    TIMEOUT,
    /** The provider refused the request because of its rate limit. */
    RATE_LIMITED,
    /** The provider is overloaded, failed, or could not be reached. */
    UNAVAILABLE,
    /** The provider rejected the request, for example because of the key or the parameters. */
    REJECTED,
    /** The model refused to answer. */
    REFUSED,
    /** The answer was cut at the output limit or the context window. */
    TRUNCATED,
    /** The answer is empty, no JSON of the output type, or ended for another reason. */
    INVALID_OUTPUT,
    /** The instructions and the data are longer than the configured limit. */
    INPUT_TOO_LARGE,
    /** The replica runs the configured number of requests already. */
    BUSY,
    /** The replica reached the configured number of requests in the last hour. */
    HOURLY_LIMIT;

    /** @return the value of the tag {@code outcome}, for example {@code rate-limited} */
    public String tag() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
