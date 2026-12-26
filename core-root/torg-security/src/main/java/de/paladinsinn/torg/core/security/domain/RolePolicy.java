/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Who grants and revokes which role, configured per application (ADR-064). Each granting role names the roles it
 * grants and revokes; {@code <family>/*} stands for every role of a scoped family. The Torg Codex, for example:
 * {@code admin} grants and revokes {@code admin}, {@code chief-editor}, and {@code editors/*}; {@code chief-editor}
 * grants and revokes {@code editors/*}. Nobody removes a protected role, for example {@code admin}, from the own
 * profile. The admin role sees, locks, and restores the profiles of others. The roles of {@code profileListRoles} see
 * the lean list of the profiles (name, user name, and roles) so that they find the profiles whose roles they change;
 * for the Torg Codex this one switch decides whether chief editors manage the {@code editors/*} roles of others.
 */
public final class RolePolicy {
    /** The wildcard scope of a family. */
    public static final String ANY_SCOPE = "*";

    private final RoleCatalogue catalogue;
    private final Map<String, Set<String>> grants;
    private final Set<String> protectedOwn;
    private final String adminRole;
    private final Set<String> profileListRoles;

    /**
     * @param catalogue    the role catalogue.
     * @param grants       the granted roles or families ({@code <family>/*}) by the granting role.
     * @param protectedOwn the roles that nobody removes from the own profile.
     * @param adminRole        the fixed role of the administrators.
     * @param profileListRoles the roles that see the lean list of the profiles besides the admin.
     * @throws IllegalArgumentException if a role is not in the catalogue or the admin role is not a fixed role.
     */
    public RolePolicy(final RoleCatalogue catalogue, final Map<String, ? extends Collection<String>> grants,
                      final Collection<String> protectedOwn, final String adminRole,
                      final Collection<String> profileListRoles) {
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        if (adminRole == null || !catalogue.fixedRoles().contains(adminRole)) {
            throw new IllegalArgumentException("The admin role must be a fixed role of the catalogue: " + adminRole);
        }
        this.adminRole = adminRole;
        Map<String, Set<String>> checked = new LinkedHashMap<>();
        (grants == null ? Map.<String, Collection<String>>of() : grants).forEach((granting, granted) -> {
            requireKnown(granting);
            Set<String> entries = new TreeSet<>();
            (granted == null ? List.<String>of() : granted).forEach(entry -> entries.add(checkedEntry(entry)));
            checked.put(granting, Set.copyOf(entries));
        });
        this.grants = Map.copyOf(checked);
        Set<String> own = new TreeSet<>();
        (protectedOwn == null ? List.<String>of() : protectedOwn).forEach(role -> own.add(requireKnown(role)));
        this.protectedOwn = Set.copyOf(own);
        Set<String> listers = new TreeSet<>();
        (profileListRoles == null ? List.<String>of() : profileListRoles)
                .forEach(role -> listers.add(requireKnown(role)));
        this.profileListRoles = Set.copyOf(listers);
    }

    private String requireKnown(final String role) {
        if (!catalogue.isKnown(role)) {
            throw new IllegalArgumentException("The role policy names a role outside the catalogue: " + role);
        }
        return role;
    }

    private String checkedEntry(final String entry) {
        if (entry != null && entry.endsWith(RoleCatalogue.SCOPE_SEPARATOR + ANY_SCOPE)) {
            String family = entry.substring(0, entry.length() - 2);
            if (!catalogue.families().contains(family)) {
                throw new IllegalArgumentException("The role policy names an unknown family: " + entry);
            }
            return entry;
        }
        return requireKnown(entry);
    }

    /**
     * @return the role catalogue.
     */
    public RoleCatalogue catalogue() {
        return catalogue;
    }

    /**
     * @return the fixed role of the administrators.
     */
    public String adminRole() {
        return adminRole;
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if the caller holds the admin role.
     */
    public boolean isAdmin(final Collection<String> callerRoles) {
        return callerRoles != null && callerRoles.contains(adminRole);
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if the caller sees the list of the profiles: the admin, or a role of
     *         {@code profileListRoles}.
     */
    public boolean listsProfiles(final Collection<String> callerRoles) {
        return isAdmin(callerRoles)
                || callerRoles != null
                && callerRoles.stream().filter(Objects::nonNull).anyMatch(profileListRoles::contains);
    }

    /**
     * @param callerRoles the roles of the caller.
     * @param role        the role to grant or revoke.
     * @return {@code true} if one of the roles of the caller grants and revokes the role.
     */
    public boolean mayChange(final Collection<String> callerRoles, final String role) {
        if (callerRoles == null || !catalogue.isKnown(role)) {
            return false;
        }
        String wildcard = catalogue.familyOf(role)
                .map(family -> family + RoleCatalogue.SCOPE_SEPARATOR + ANY_SCOPE).orElse(role);
        return grantedBy(callerRoles).anyMatch(granted -> granted.contains(role) || granted.contains(wildcard));
    }

    private java.util.stream.Stream<Set<String>> grantedBy(final Collection<String> callerRoles) {
        return callerRoles.stream().filter(Objects::nonNull).map(grants::get).filter(Objects::nonNull);
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return the fixed roles that the caller grants and revokes, sorted; for the controls of a form.
     */
    public Set<String> changeableFixedRoles(final Collection<String> callerRoles) {
        Set<String> result = new TreeSet<>();
        catalogue.fixedRoles().stream().filter(role -> mayChange(callerRoles, role)).forEach(result::add);
        return result;
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return the scoped families whose roles the caller grants and revokes, sorted.
     */
    public Set<String> changeableFamilies(final Collection<String> callerRoles) {
        Set<String> result = new TreeSet<>();
        if (callerRoles != null) {
            catalogue.families().stream()
                    .filter(family -> grantedBy(callerRoles).anyMatch(
                            granted -> granted.contains(family + RoleCatalogue.SCOPE_SEPARATOR + ANY_SCOPE)))
                    .forEach(result::add);
        }
        return result;
    }

    /**
     * @param role a role.
     * @return {@code true} if nobody removes the role from the own profile.
     */
    public boolean isProtectedOwn(final String role) {
        return protectedOwn.contains(role);
    }
}
