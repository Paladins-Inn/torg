/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * The identity provider (Keycloak) could not read or change the roles of a user: it is not configured, not reachable,
 * or refused the request. A change of the roles that ends with this exception changed nothing (ADR-056).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class IdentityProviderUnavailableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param message the reason, without personal data.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public IdentityProviderUnavailableException(final String message) {
        super(message);
    }

    /**
     * @param message the reason, without personal data.
     * @param cause   the failure of the call.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public IdentityProviderUnavailableException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
