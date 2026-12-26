/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * The closed role catalogue of an application (ADR-064): the fixed role groups and the scoped role-group families.
 * Roles are stored as strings: a fixed role by its name, for example {@code chief-editor}, and a scoped role as
 * {@code <family>/<scope>}, for example {@code editors/CORE}.
 *
 * <p>A fixed role grants the authority {@code ROLE_<NAME>} in upper case with underscores, for example
 * {@code ROLE_CHIEF_EDITOR}; a scoped role grants the prefix of its family followed by the scope as written, for example
 * {@code ROLE_EDITOR_CORE}. Role names are compared exactly: case-sensitive and without trimming.</p>
 */
public final class RoleCatalogue {
    /** The prefix of every authority. */
    public static final String AUTHORITY_PREFIX = "ROLE_";
    /** The longest role (column {@code role}). */
    public static final int MAX_ROLE_LENGTH = 255;
    /** The separator between family and scope. */
    public static final char SCOPE_SEPARATOR = '/';

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9-]{0,63}");
    private static final Pattern AUTHORITY = Pattern.compile("ROLE_[A-Z0-9_]*");

    private final Set<String> fixed;
    private final Map<String, String> scoped;

    /**
     * @param fixed  the fixed role groups; lowercase letters, digits, and hyphens.
     * @param scoped the scoped families by name with the prefix of their authorities, which starts with
     *               {@code ROLE_}.
     * @throws IllegalArgumentException if a name or a prefix is malformed, or a name is both fixed and scoped.
     */
    public RoleCatalogue(final Collection<String> fixed, final Map<String, String> scoped) {
        Set<String> names = new LinkedHashSet<>();
        for (String name : fixed == null ? List.<String>of() : fixed) {
            names.add(checkedName(name));
        }
        Map<String, String> families = new LinkedHashMap<>();
        (scoped == null ? Map.<String, String>of() : scoped).forEach((family, prefix) -> {
            if (names.contains(checkedName(family))) {
                throw new IllegalArgumentException("A role group is both fixed and scoped: " + family);
            }
            if (prefix == null || !AUTHORITY.matcher(prefix).matches()) {
                throw new IllegalArgumentException("The authority prefix of a scoped role group must start with "
                        + "ROLE_ and contain only A-Z, 0-9, and _: " + family);
            }
            families.put(family, prefix);
        });
        this.fixed = Set.copyOf(names);
        this.scoped = Map.copyOf(families);
    }

    private static String checkedName(final String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("A role group name must have 1 to 64 lowercase letters, digits, or "
                    + "hyphens and start with a letter: " + name);
        }
        return name;
    }

    /**
     * @return the fixed role groups, sorted.
     */
    public Set<String> fixedRoles() {
        return new TreeSet<>(fixed);
    }

    /**
     * @return the scoped families, sorted.
     */
    public Set<String> families() {
        return new TreeSet<>(scoped.keySet());
    }

    /**
     * @param family the name of a family.
     * @param scope  the scope, for example a codex id.
     * @return the role {@code <family>/<scope>}.
     * @throws IllegalArgumentException if the family is unknown or the role is not valid.
     */
    public String scopedRole(final String family, final String scope) {
        if (!scoped.containsKey(family)) {
            throw new IllegalArgumentException("Unknown scoped role group: " + family);
        }
        String role = family + SCOPE_SEPARATOR + scope;
        if (!isKnown(role)) {
            throw new IllegalArgumentException("The scope of a role is not valid.");
        }
        return role;
    }

    /**
     * @param role a role; may be {@code null}.
     * @return {@code true} if the role is a fixed role or a valid role of a scoped family. A scope is not empty and
     *         contains neither a slash nor white space; the role has at most {@value #MAX_ROLE_LENGTH} characters.
     */
    public boolean isKnown(final String role) {
        if (role == null || role.length() > MAX_ROLE_LENGTH) {
            return false;
        }
        if (fixed.contains(role)) {
            return true;
        }
        return familyOf(role).isPresent();
    }

    /**
     * @param role a role.
     * @return the family of a valid scoped role; empty for fixed, unknown, or malformed roles.
     */
    public Optional<String> familyOf(final String role) {
        if (role == null) {
            return Optional.empty();
        }
        int separator = role.indexOf(SCOPE_SEPARATOR);
        if (separator < 0) {
            return Optional.empty();
        }
        String family = role.substring(0, separator);
        String scope = role.substring(separator + 1);
        if (!scoped.containsKey(family) || !validScope(scope)) {
            return Optional.empty();
        }
        return Optional.of(family);
    }

    private static boolean validScope(final String scope) {
        if (scope.isEmpty()) {
            return false;
        }
        for (int i = 0; i < scope.length(); i++) {
            char c = scope.charAt(i);
            if (c == SCOPE_SEPARATOR || Character.isWhitespace(c) || Character.isISOControl(c)) {
                return false;
            }
        }
        return true;
    }

    /**
     * @param role a known role.
     * @return the authority of the role, for example {@code ROLE_CHIEF_EDITOR} or {@code ROLE_EDITOR_CORE}.
     * @throws IllegalArgumentException if the role is not known.
     */
    public String authorityOf(final String role) {
        if (fixed.contains(role)) {
            return AUTHORITY_PREFIX + role.toUpperCase(Locale.ROOT).replace('-', '_');
        }
        return familyOf(role)
                .map(family -> scoped.get(family) + role.substring(family.length() + 1))
                .orElseThrow(() -> new IllegalArgumentException("Unknown role."));
    }

    /**
     * @param authority an authority, for example {@code ROLE_EDITOR_CORE}; may be {@code null}.
     * @return the role of the authority; fixed roles win over scoped families; empty if no role grants it.
     */
    public Optional<String> roleOfAuthority(final String authority) {
        if (authority == null) {
            return Optional.empty();
        }
        Optional<String> fixedRole = fixed.stream().filter(role -> authorityOf(role).equals(authority)).findFirst();
        if (fixedRole.isPresent()) {
            return fixedRole;
        }
        return scoped.entrySet().stream()
                .filter(family -> authority.startsWith(family.getValue()))
                .map(family -> family.getKey() + SCOPE_SEPARATOR + authority.substring(family.getValue().length()))
                .filter(this::isKnown)
                .findFirst();
    }

    /**
     * @param roles roles, for example from a request; unknown and {@code null} entries are dropped.
     * @return the known roles, sorted.
     */
    public Set<String> knownOf(final Collection<String> roles) {
        Set<String> result = new TreeSet<>();
        if (roles != null) {
            roles.stream().filter(Objects::nonNull).filter(this::isKnown).forEach(result::add);
        }
        return result;
    }
}
