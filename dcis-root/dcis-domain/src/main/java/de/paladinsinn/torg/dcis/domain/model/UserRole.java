/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The roles of a user profile, exactly the user roles of {@code roles.adoc} (ADR-056). The identity provider (Keycloak)
 * holds them as groups of the same name in lower case, for example {@code commander}; the DCIS turns a group into the
 * role of the same name in upper case ({@code KeycloakGroupAuthoritiesMapper}). {@code Operative} and {@code User} of
 * {@code roles.adoc} are no roles of a profile: an operative is a data object, and every signed-in user is a user.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public enum UserRole {
    /**
     * The handler of operatives. A profile gets it at its creation by the first login of the web UI; the owner adds and
     * removes it afterwards like {@link #COMMANDER} (ADR-056).
     */
    HANDLER,
    /** The commander of missions, the game master. */
    COMMANDER,
    /** The organiser of the shared campaign. */
    ORGA,
    /** The arbitrator of conflicts. */
    JUDGE,
    /** The administrator of the system. */
    ADMIN;

    /** The role that a profile gets at its creation by the first login of the web UI; it is no fixed role. */
    public static final UserRole BASE = HANDLER;

    /**
     * @return the name of the group at the identity provider, for example {@code commander}.
     */
    public String getGroup() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param name the name of a role, for example {@code COMMANDER} or {@code commander}; may be {@code null}.
     * @return the role; empty if the name names no role of a user profile.
     */
    public static Optional<UserRole> of(final String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(role -> role.name().equals(normalized)).findFirst();
    }

    /**
     * @param names the names of roles, for example the roles of a token; unknown names are ignored.
     * @return the roles of a user profile among the names, with the {@link #BASE} role of a new profile.
     */
    public static Set<UserRole> withBase(final Collection<String> names) {
        Set<UserRole> result = allOf(names);
        result.add(BASE);
        return result;
    }

    /**
     * @param names the names of roles, for example the roles of a token; unknown names are ignored.
     * @return exactly the roles of a user profile among the names; empty if there is none.
     */
    public static Set<UserRole> allOf(final Collection<String> names) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        if (names != null) {
            names.stream().filter(Objects::nonNull).map(UserRole::of).flatMap(Optional::stream).forEach(result::add);
        }
        return result;
    }
}
