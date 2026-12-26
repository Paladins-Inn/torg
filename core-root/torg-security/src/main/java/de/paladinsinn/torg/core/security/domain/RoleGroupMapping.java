/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Maps the Keycloak groups of a user to the roles of the role catalogue and back (ADR-056, ADR-064). The list is
 * closed: only the group at the exact path {@code /<parent>/<role>} grants a role, for example
 * {@code /torg-codex/chief-editor} grants {@code chief-editor} and {@code /torg-codex/editors/CORE} grants
 * {@code editors/CORE}. Paths are compared exactly: case-sensitive and without trimming. A group name without path, the
 * same names at another path, deeper groups, and all other groups grant nothing, so the group mapper of the identity
 * provider must send full group paths.
 */
public final class RoleGroupMapping {
    private final RoleCatalogue catalogue;
    private final String base;

    /**
     * @param catalogue the role catalogue.
     * @param parent    the parent group of the role groups; slashes and blanks at both ends are dropped; {@code null}
     *                  or blank for top-level role groups.
     */
    public RoleGroupMapping(final RoleCatalogue catalogue, final String parent) {
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        String normalized = normalizedParent(parent);
        this.base = normalized.isEmpty() ? "" : "/" + normalized;
    }

    /**
     * @return the role catalogue.
     */
    public RoleCatalogue catalogue() {
        return catalogue;
    }

    /**
     * @param role a known role.
     * @return the exact path of the group of the role, for example {@code /torg-codex/editors/CORE}.
     * @throws IllegalArgumentException if the role is not known.
     */
    public String groupPathOf(final String role) {
        if (!catalogue.isKnown(role)) {
            throw new IllegalArgumentException("Unknown role.");
        }
        return base + "/" + role;
    }

    /**
     * @param group the full path of a group; may be {@code null}.
     * @return the role whose group is exactly this group; empty for every other group.
     */
    public Optional<String> roleOf(final String group) {
        String prefix = base + "/";
        if (group == null || !group.startsWith(prefix)) {
            return Optional.empty();
        }
        String role = group.substring(prefix.length());
        return catalogue.isKnown(role) ? Optional.of(role) : Optional.empty();
    }

    /**
     * @param groups the full paths of the groups of a user; may be {@code null}.
     * @return the roles of the groups, sorted.
     */
    public Set<String> rolesOf(final Collection<String> groups) {
        Set<String> result = new TreeSet<>();
        if (groups != null) {
            groups.stream().map(this::roleOf).flatMap(Optional::stream).forEach(result::add);
        }
        return result;
    }

    /** Strips blanks and the slashes at both ends. */
    private static String normalizedParent(final String parent) {
        if (parent == null) {
            return "";
        }
        String trimmed = parent.strip();
        int start = 0;
        int end = trimmed.length();
        while (start < end && trimmed.charAt(start) == '/') {
            start++;
        }
        while (end > start && trimmed.charAt(end - 1) == '/') {
            end--;
        }
        return trimmed.substring(start, end);
    }
}
