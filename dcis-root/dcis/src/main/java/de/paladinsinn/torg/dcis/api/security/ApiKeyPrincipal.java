/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The principal of a request to the REST API with an API key (ADR-061): the user of the user profile of the key. It
 * offers the claims {@code iss} and {@code sub} of the profile like a token, so that {@code OperativeCallerFactory}
 * gives the use cases the same identity as for the login of the user (ADR-056).
 *
 * @param name      the user name of the profile.
 * @param profileId the id of the user profile.
 * @param keyId     the id of the API key.
 * @param prefix    the prefix of the API key, no secret.
 * @param issuer    the OpenID Connect issuer of the profile.
 * @param subject   the OpenID Connect subject of the profile.
 */
public record ApiKeyPrincipal(
        String name, UUID profileId, UUID keyId, String prefix, String issuer, String subject)
        implements AuthenticatedPrincipal, ClaimAccessor {
    /**
     * Validates the principal.
     *
     * @param name      the user name of the profile.
     * @param profileId the id of the user profile.
     * @param keyId     the id of the API key.
     * @param prefix    the prefix of the API key.
     * @param issuer    the OpenID Connect issuer of the profile.
     * @param subject   the OpenID Connect subject of the profile.
     */
    public ApiKeyPrincipal {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(keyId, "keyId");
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Map<String, Object> getClaims() {
        Map<String, Object> claims = new HashMap<>();
        if (issuer != null) {
            claims.put(IdTokenClaimNames.ISS, issuer);
        }
        if (subject != null) {
            claims.put(IdTokenClaimNames.SUB, subject);
        }
        return Map.copyOf(claims);
    }
}
