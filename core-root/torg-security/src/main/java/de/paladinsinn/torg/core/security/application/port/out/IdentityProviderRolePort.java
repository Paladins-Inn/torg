/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Driven port: the roles of a user at the identity provider (Keycloak, ADR-056, ADR-064). The identity provider holds a
 * role as the group at the path of the role ({@code RoleGroupMapping#groupPathOf}); other groups of the user stay
 * untouched. The roles are role names of the catalogue; the adapter ignores groups outside it.
 */
public interface IdentityProviderRolePort {
    /**
     * @param subject the OpenID Connect subject, the user id at the identity provider.
     * @return the roles of the user.
     * @throws de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException if the
     *         provider is not configured, not reachable, or refuses the request.
     */
    Set<String> roles(String subject);

    /**
     * Gives the user exactly the roles: grants the missing and revokes the others. A missing group of a scoped role,
     * for example {@code /torg-codex/editors/<codex-id>}, is created first. If a single change fails, the adapter sets
     * back the changes it made and throws.
     *
     * @param subject the OpenID Connect subject.
     * @param roles   the roles the user shall have.
     * @return the roles the user had before.
     * @throws de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException if the
     *         provider is not configured, not reachable, or refuses the request.
     */
    Set<String> replaceRoles(String subject, Set<String> roles);

    /**
     * Grants one role and keeps the other roles of the user, with the write path of {@link #replaceRoles}.
     *
     * @param subject the OpenID Connect subject.
     * @param role    the role to grant.
     * @throws de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException if the
     *         provider is not configured, not reachable, or refuses the request.
     */
    default void grant(final String subject, final String role) {
        Set<String> roles = new TreeSet<>(roles(subject));
        if (roles.add(role)) {
            replaceRoles(subject, Set.copyOf(roles));
        }
    }

    /**
     * Reads the roles of an active account for the check of an API key (ADR-061).
     *
     * @param subject the OpenID Connect subject.
     * @return the roles; empty if the user is missing or disabled.
     * @throws de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException if the
     *         provider is not configured, not reachable, or refuses the request.
     */
    Optional<Set<String>> activeRoles(String subject);
}
