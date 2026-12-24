/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * A change of an existing API key (ADR-061): the owner changes the details, an admin the rate limit; an admin who
 * owns the key changes both at once.
 *
 * @param details   the new description, roles, and expiry; {@code null} to keep them. Only the owner changes them.
 * @param rateLimit the new rate limit in requests per minute, {@code -1} for no limit; {@code null} to keep it. Only
 *                  an admin changes it.
 */
public record ApiKeyChange(ApiKeyDetails details, Integer rateLimit) {
    /**
     * @param details the new description, roles, and expiry.
     * @return a change of the details only.
     */
    public static ApiKeyChange ofDetails(final ApiKeyDetails details) {
        return new ApiKeyChange(details, null);
    }

    /**
     * @param rateLimit the new rate limit.
     * @return a change of the rate limit only.
     */
    public static ApiKeyChange ofRateLimit(final int rateLimit) {
        return new ApiKeyChange(null, rateLimit);
    }

    /**
     * @return {@code true} if the change neither changes the details nor the rate limit.
     */
    public boolean isEmpty() {
        return details == null && rateLimit == null;
    }
}
