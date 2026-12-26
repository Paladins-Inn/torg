/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.keycloak;

import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;

import java.util.Optional;
import java.util.Set;

/**
 * The roles at the identity provider without a configured SSO client (ADR-056, ADR-064): every call fails, so no role
 * changes, and an API key works only while the stored roles of its profile are recent (fail closed, ADR-061).
 */
public class UnconfiguredRoleAdapter implements IdentityProviderRolePort {
    /** The reason of every failure. */
    static final String NOT_CONFIGURED = "The Keycloak admin client is not configured.";

    @Override
    public Set<String> roles(final String subject) {
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED, null);
    }

    @Override
    public Set<String> replaceRoles(final String subject, final Set<String> roles) {
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED, null);
    }

    @Override
    public Optional<Set<String>> activeRoles(final String subject) {
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED, null);
    }
}
