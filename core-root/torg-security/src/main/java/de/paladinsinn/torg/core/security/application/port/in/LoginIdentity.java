/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Objects;
import java.util.Set;

/**
 * The verified identity of an OpenID Connect login or a bearer token (ADR-064).
 *
 * @param issuer   the issuer.
 * @param subject  the subject.
 * @param userName the {@code preferred_username}; {@code null} or blank for the subject.
 * @param name     the name; may be {@code null}.
 * @param email    the email address; may be {@code null}.
 * @param roles    the roles of the role groups of the login ({@code RoleGroupMapping}).
 * @param timeZone the time zone of the browser; may be {@code null}.
 */
public record LoginIdentity(String issuer, String subject, String userName, String name, String email,
                            Set<String> roles, String timeZone) {
    /**
     * Validates the identity and copies the roles.
     */
    public LoginIdentity {
        Objects.requireNonNull(issuer, "issuer");
        Objects.requireNonNull(subject, "subject");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    @Override
    public String toString() {
        return "LoginIdentity[roles=" + roles + "]";
    }
}
