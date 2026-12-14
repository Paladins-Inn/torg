/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Objects;
import java.util.Set;

/**
 * The caller of an operative use case.
 *
 * @param name  the principal name; equals the namespace of the caller's operatives.
 * @param roles the roles of the caller without {@code ROLE_} prefix (e.g. {@code PLAYER}, {@code ORGA}).
 */
public record OperativeCaller(String name, Set<String> roles) {
    /** Roles that may change every operative. */
    public static final Set<String> PRIVILEGED_ROLES = Set.of("ORGA", "ADMIN");

    /**
     * Validates and normalizes the caller.
     *
     * @param name  the principal name.
     * @param roles the roles of the caller.
     */
    public OperativeCaller {
        Objects.requireNonNull(name, "name");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /**
     * @return the caller for requests without authentication (empty name, no roles).
     */
    public static OperativeCaller anonymous() {
        return new OperativeCaller("", Set.of());
    }

    /**
     * @return {@code true} if the caller is not authenticated.
     */
    public boolean isAnonymous() {
        return name.isEmpty();
    }

    /**
     * @return {@code true} if the caller may change every operative.
     */
    public boolean isPrivileged() {
        return roles.stream().anyMatch(PRIVILEGED_ROLES::contains);
    }

    /**
     * Nobody owns the namespace of pseudonymized operatives ({@link Operative#PSEUDONYM_NAMESPACE}), not even a user
     * of that name: otherwise such a user could read and change every pseudonymized operative (TR-010).
     *
     * @param nameSpace the namespace of an operative.
     * @return {@code true} if the caller owns operatives of this namespace.
     */
    public boolean owns(final String nameSpace) {
        return !isAnonymous() && !Operative.PSEUDONYM_NAMESPACE.equals(nameSpace) && name.equals(nameSpace);
    }
}
