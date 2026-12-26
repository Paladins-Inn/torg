/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The result of a successful authentication with an API key (ADR-061): the identity of the profile, the effective roles
 * (the roles of the key that the owner still holds), and the rate limit of the key.
 *
 * @param keyId     the id of the key.
 * @param prefix    the prefix of the key, no secret.
 * @param profileId the id of the profile.
 * @param userName  the user name of the profile.
 * @param issuer    the OpenID Connect issuer of the profile.
 * @param subject   the OpenID Connect subject of the profile.
 * @param roles     the effective roles.
 * @param rateLimit the most requests per minute; zero or below for no limit.
 */
public record ApiKeySignIn(UUID keyId, String prefix, UUID profileId, String userName, String issuer, String subject,
                           Set<String> roles, int rateLimit) {
    /**
     * Validates the result and copies the roles.
     */
    public ApiKeySignIn {
        Objects.requireNonNull(keyId, "keyId");
        Objects.requireNonNull(profileId, "profileId");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /**
     * @return {@code true} if the key has a rate limit.
     */
    public boolean isRateLimited() {
        return rateLimit > 0;
    }

    /**
     * @return the caller of the use cases for a request with the key.
     */
    public SecurityCaller caller() {
        return new SecurityCaller(profileId, issuer, subject, roles);
    }
}
