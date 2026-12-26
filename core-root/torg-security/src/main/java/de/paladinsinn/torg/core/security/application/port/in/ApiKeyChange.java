/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/**
 * A change of an existing API key (ADR-061): the owner changes the details, an admin the rate limit.
 *
 * @param details   the new description, roles, and expiry; {@code null} to keep them. Only the owner changes them.
 * @param rateLimit the new rate limit per minute, {@code -1} for none; {@code null} to keep it. Only an admin changes
 *                  it.
 */
public record ApiKeyChange(ApiKeyDetails details, Integer rateLimit) {
    /**
     * @return {@code true} if the change changes neither the details nor the rate limit.
     */
    public boolean isEmpty() {
        return details == null && rateLimit == null;
    }
}
