/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Optional;

/**
 * Driving port: the authentication of a request with an API key (ADR-061).
 */
public interface ApiKeyLogin {
    /**
     * Checks a key that a client sent and records its use, at most once per minute.
     *
     * @param presented the key in plain text; may be {@code null} or malformed.
     * @return the profile of the key with the effective roles and the rate limit; empty if the key is malformed,
     *         unknown, revoked, or expired, if its profile is missing or not active, or if the roles of the owner cannot
     *         be checked at the identity provider.
     */
    Optional<ApiKeySignIn> authenticate(String presented);
}
