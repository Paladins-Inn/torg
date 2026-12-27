/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.springframework.security.authentication.AuthenticationServiceException;

/**
 * The state of the user profile of a bearer token is unknown: the profile cannot be read, and no earlier result is known
 * (ADR-064). The request is refused, because the profile may be locked or may have lost a role of the token.
 * {@link ProfileUnavailableFilter} answers it as a temporary failure.
 */
public class ProfileUnavailableException extends AuthenticationServiceException {
    private static final long serialVersionUID = 1L;

    /** The exception names no user and no cause; the log has the class of the cause. */
    public ProfileUnavailableException() {
        super("The user profile of the bearer token is not available.");
    }
}
