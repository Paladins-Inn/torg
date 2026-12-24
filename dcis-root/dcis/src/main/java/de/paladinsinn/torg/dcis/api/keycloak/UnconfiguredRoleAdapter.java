/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.keycloak;

import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Optional;
import java.util.Set;

/**
 * The roles at the identity provider without a configured admin client (ADR-056): every call fails, so no role changes
 * and the login works with the roles of the token only.
 */
public class UnconfiguredRoleAdapter implements IdentityProviderRolePort {
    /** The reason of every failure. */
    static final String NOT_CONFIGURED = "The Keycloak admin client is not configured.";

    @Override
    public Set<UserRole> roles(final String subject) {
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED);
    }

    @Override
    public void grant(final String subject, final UserRole role) {
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED);
    }

    @Override
    public Set<UserRole> replaceRoles(final String subject, final Set<UserRole> roles) {
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED);
    }

    @Override
    public Optional<Set<UserRole>> activeRoles(final String subject) {
        // Fail closed: without an admin client, an API key works only while the stored roles are recent (ADR-061).
        throw new IdentityProviderUnavailableException(NOT_CONFIGURED);
    }
}
