/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Optional;

/**
 * Driving port: the authentication of a request to the REST API with an API key (ADR-061). The request works with the
 * roles of the key that the user of the profile still holds: the roles of the profile, which the role check keeps in
 * step with the identity provider (ADR-056).
 */
public interface ApiKeyLogin {
    /**
     * Checks a key that a client sent and records its use, at most once per minute.
     *
     * @param presented the key in plain text; may be {@code null} or malformed.
     * @return the profile of the key with the effective roles and the rate limit of the key; empty if the key is
     *         malformed, unknown, revoked, or expired, or if its profile is missing or deactivated.
     */
    Optional<ApiKeySignIn> authenticate(String presented);
}
