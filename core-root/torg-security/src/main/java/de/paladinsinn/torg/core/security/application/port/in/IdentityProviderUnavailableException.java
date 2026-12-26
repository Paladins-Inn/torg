/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/** The identity provider is not configured, not reachable, or refuses the request. */
public class IdentityProviderUnavailableException extends RuntimeException {
    /**
     * @param message the reason, without personal data.
     * @param cause   the cause; may be {@code null}.
     */
    public IdentityProviderUnavailableException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
