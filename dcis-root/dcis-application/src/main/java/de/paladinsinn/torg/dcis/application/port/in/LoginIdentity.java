/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Objects;
import java.util.Set;

/**
 * The verified identity of an OpenID Connect login: the data the identity provider (Keycloak) gives about the user.
 *
 * @param issuer   the issuer of the ID token.
 * @param subject  the subject of the ID token, the user id at the identity provider.
 * @param userName the {@code preferred_username}; the subject if the token has none.
 * @param name     the full name of the user, may be {@code null}.
 * @param email    the email address of the user, may be {@code null}.
 * @param roles    the role names of the token without {@code ROLE_} prefix, for example {@code COMMANDER}.
 */
public record LoginIdentity(String issuer, String subject, String userName, String name, String email,
                            Set<String> roles) {
    /**
     * Validates and normalizes the identity.
     *
     * @param issuer   the issuer of the ID token.
     * @param subject  the subject of the ID token.
     * @param userName the {@code preferred_username}.
     * @param name     the full name of the user.
     * @param email    the email address of the user.
     * @param roles    the role names of the token.
     */
    public LoginIdentity {
        Objects.requireNonNull(issuer, "issuer");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(userName, "userName");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
