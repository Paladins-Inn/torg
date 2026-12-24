/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The result of a successful authentication with an API key (ADR-061): the identity of the user profile of the key,
 * the effective roles of the request (the roles of the key that the profile still holds), and the rate limit of the
 * key.
 *
 * @param keyId     the id of the key.
 * @param prefix    the prefix of the key, no secret.
 * @param profileId the id of the user profile.
 * @param userName  the user name of the profile.
 * @param issuer    the OpenID Connect issuer of the profile.
 * @param subject   the OpenID Connect subject of the profile.
 * @param roles     the effective roles of the request.
 * @param rateLimit the most requests per minute with the key; zero or below for no limit.
 */
public record ApiKeySignIn(
        UUID keyId, String prefix, UUID profileId, String userName, String issuer, String subject,
        Set<UserRole> roles, int rateLimit) {
    /**
     * Validates and normalizes the result.
     *
     * @param keyId     the id of the key.
     * @param prefix    the prefix of the key.
     * @param profileId the id of the user profile.
     * @param userName  the user name of the profile.
     * @param issuer    the OpenID Connect issuer of the profile.
     * @param subject   the OpenID Connect subject of the profile.
     * @param roles     the effective roles of the request.
     * @param rateLimit the most requests per minute with the key.
     */
    public ApiKeySignIn {
        Objects.requireNonNull(keyId, "keyId");
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(userName, "userName");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /**
     * A result without a rate limit.
     *
     * @param keyId     the id of the key.
     * @param prefix    the prefix of the key.
     * @param profileId the id of the user profile.
     * @param userName  the user name of the profile.
     * @param issuer    the OpenID Connect issuer of the profile.
     * @param subject   the OpenID Connect subject of the profile.
     * @param roles     the effective roles of the request.
     */
    public ApiKeySignIn(
            final UUID keyId, final String prefix, final UUID profileId, final String userName, final String issuer,
            final String subject, final Set<UserRole> roles) {
        this(keyId, prefix, profileId, userName, issuer, subject, roles, ApiKey.UNLIMITED);
    }

    /**
     * @return {@code true} if the key has a rate limit: at least one request per minute.
     */
    public boolean isRateLimited() {
        return rateLimit > 0;
    }
}
