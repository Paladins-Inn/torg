/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;

/**
 * The validators of the bearer tokens of the REST APIs (ADR-007). The audience of the access tokens is the client id of
 * the application, which the ID tokens of the login carry as well; Keycloak marks access tokens with the claim
 * {@value #TOKEN_TYPE_CLAIM} {@value #ACCESS_TOKEN_TYPE} and ID tokens with {@code ID}.
 */
public final class AccessTokenValidators {
    /** The claim of a Keycloak token that names its type. */
    public static final String TOKEN_TYPE_CLAIM = "typ";
    /** The type of a Keycloak access token. */
    public static final String ACCESS_TOKEN_TYPE = "Bearer";

    private AccessTokenValidators() {
    }

    /**
     * Spring Boot adds a bean of this type to the validators of its {@code JwtDecoder}.
     *
     * @return the validator that accepts only access tokens.
     */
    public static OAuth2TokenValidator<Jwt> bearerTokenType() {
        return new JwtClaimValidator<String>(TOKEN_TYPE_CLAIM, ACCESS_TOKEN_TYPE::equals);
    }
}
