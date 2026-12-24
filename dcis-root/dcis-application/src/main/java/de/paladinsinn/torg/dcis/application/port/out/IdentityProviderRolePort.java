/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Optional;
import java.util.Set;

/**
 * Driven port: the roles of a user at the identity provider (Keycloak, ADR-056). The identity provider holds a role as
 * the group {@link UserRole#getGroup()}; other groups of the user stay untouched.
 */
public interface IdentityProviderRolePort {
    /**
     * @param subject the OpenID Connect subject, the user id at the identity provider.
     * @return the roles of the user at the identity provider.
     * @throws de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException if the provider is
     *         not configured, not reachable, or refuses the request
     */
    Set<UserRole> roles(String subject);

    /**
     * Adds one role to the user; the other groups of the user stay. The login that creates a profile uses it for the
     * missing role {@code HANDLER} only.
     *
     * @param subject the OpenID Connect subject, the user id at the identity provider.
     * @param role    the role to add.
     * @throws de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException if the provider is
     *         not configured, not reachable, or refuses the request
     */
    void grant(String subject, UserRole role);

    /**
     * Gives the user exactly the roles: grants the missing roles and revokes the others. Only the explicit change of
     * the roles by an admin calls it, never the login (ADR-056). If a single change fails, the
     * adapter sets back the changes it made before and throws.
     *
     * @param subject the OpenID Connect subject, the user id at the identity provider.
     * @param roles   the roles the user shall have.
     * @return the roles the user had before the change.
     * @throws de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException if the provider is
     *         not configured, not reachable, or refuses the request
     */
    Set<UserRole> replaceRoles(String subject, Set<UserRole> roles);

    /**
     * Reads the roles of an active account (ADR-061): the check of an API key whose stored roles are no longer recent.
     *
     * @param subject the OpenID Connect subject, the user id at the identity provider.
     * @return the roles of the user; empty if the identity provider has no such user or the account is disabled.
     * @throws de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException if the provider is
     *         not configured, not reachable, or refuses the request
     */
    Optional<Set<UserRole>> activeRoles(String subject);
}
