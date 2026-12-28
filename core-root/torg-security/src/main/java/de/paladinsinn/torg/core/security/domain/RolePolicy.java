/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import lombok.Builder;

import java.util.Collection;
import java.util.EnumSet;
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
 *
 * <p>The optional {@link Rules} of an application extend the policy (ADR-056, ADR-064); without them every set is
 * empty and the policy behaves as described above:</p>
 * <ul>
 *     <li>{@code selfService}: the roles that the owner grants and revokes on the own profile;</li>
 *     <li>{@code resignable}: the roles that the owner resigns from the own profile;</li>
 *     <li>{@code notOnOwn}: the granting roles whose grants never apply to the own profile;</li>
 *     <li>{@code managerRoles}: the roles that see and manage every profile, closed ones included, and reload its
 *     roles, but grant nothing by this;</li>
 *     <li>{@code keyViewerRoles}: the roles that list and revoke the API keys of every profile;</li>
 *     <li>{@code restoreRoles} and {@code ownerRestores}: who opens a closed account again besides the admin;</li>
 *     <li>{@code idSearchRoles}: the roles that find every profile by its complete id in the profile list, whatever
 *     its state and visibility, in the lean view only;</li>
 *     <li>{@code baseRole}: the role of a new profile at its first web login;</li>
 *     <li>{@code publicProfiles}: active, publicly visible profiles are visible to everyone, anonymous users
 *     included;</li>
 *     <li>{@code historyReadAllRoles} and {@code manualHistory}: who reads every history entry, and who adds manual
 *     entries of which visibility (ADR-053).</li>
 * </ul>
 */
public final class RolePolicy {
    /** The wildcard scope of a family. */
    public static final String ANY_SCOPE = "*";

    private final RoleCatalogue catalogue;
    private final Map<String, Set<String>> grants;
    private final Set<String> protectedOwn;
    private final String adminRole;
    private final Set<String> profileListRoles;
    private final Rules rules;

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
        this(catalogue, grants, protectedOwn, adminRole, profileListRoles, Rules.NONE);
    }

    /**
     * @param catalogue        the role catalogue.
     * @param grants           the granted roles or families ({@code <family>/*}) by the granting role.
     * @param protectedOwn     the roles that nobody removes from the own profile.
     * @param adminRole        the fixed role of the administrators.
     * @param profileListRoles the roles that see the lean list of the profiles besides the admin.
     * @param rules            the extensions of the policy; {@code null} for none.
     * @throws IllegalArgumentException if a role is not in the catalogue, the base role is no fixed role, or the admin
     *                                  role is not a fixed role.
     */
    @SuppressWarnings("java:S107") // the parts of the policy of an application
    public RolePolicy(final RoleCatalogue catalogue, final Map<String, ? extends Collection<String>> grants,
                      final Collection<String> protectedOwn, final String adminRole,
                      final Collection<String> profileListRoles, final Rules rules) {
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
        this.rules = rules == null ? Rules.NONE : rules;
        known(this.rules.selfService());
        known(this.rules.resignable());
        known(this.rules.notOnOwn());
        known(this.rules.managerRoles());
        known(this.rules.keyViewerRoles());
        known(this.rules.restoreRoles());
        known(this.rules.idSearchRoles());
        known(this.rules.historyReadAllRoles());
        known(this.rules.manualHistory().keySet());
        if (this.rules.baseRole() != null && !catalogue.fixedRoles().contains(this.rules.baseRole())) {
            throw new IllegalArgumentException("The base role must be a fixed role of the catalogue: "
                    + this.rules.baseRole());
        }
    }

    private void known(final Collection<String> roles) {
        roles.forEach(this::requireKnown);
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
        } else {
            requireKnown(entry);
        }
        return entry;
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

    /**
     * @param callerRoles the roles of the caller.
     * @param role        the role to grant.
     * @param own         whether the caller changes the own profile.
     * @return {@code true} if the caller grants the role: by a granting role (on the own profile only one outside
     *         {@code notOnOwn}), or as a role of {@code selfService} on the own profile.
     */
    public boolean mayGrant(final Collection<String> callerRoles, final String role, final boolean own) {
        if (callerRoles == null || !catalogue.isKnown(role)) {
            return false;
        }
        if (own && rules.selfService().contains(role)) {
            return true;
        }
        Collection<String> granting = own ? callerRoles.stream().filter(Objects::nonNull)
                .filter(candidate -> !rules.notOnOwn().contains(candidate)).toList() : callerRoles;
        return mayChange(granting, role);
    }

    /**
     * @param callerRoles the roles of the caller.
     * @param role        the role to revoke.
     * @param own         whether the caller changes the own profile.
     * @return {@code true} if the caller revokes the role: like {@link #mayGrant}, or as a role of {@code resignable}
     *         on the own profile.
     */
    public boolean mayRevoke(final Collection<String> callerRoles, final String role, final boolean own) {
        return mayGrant(callerRoles, role, own) || own && catalogue.isKnown(role)
                && rules.resignable().contains(role);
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
     * @param own         whether the caller changes the own profile.
     * @return the fixed roles that the caller both grants and revokes on the profile, sorted; for the controls of a
     *         form.
     */
    public Set<String> changeableFixedRoles(final Collection<String> callerRoles, final boolean own) {
        Set<String> result = new TreeSet<>();
        catalogue.fixedRoles().stream().filter(role -> mayGrant(callerRoles, role, own)).forEach(result::add);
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

    /**
     * @return the extensions of the policy.
     */
    public Rules rules() {
        return rules;
    }

    /**
     * @param role a role.
     * @return {@code true} if the owner resigns the role from the own profile.
     */
    public boolean isResignable(final String role) {
        return rules.resignable().contains(role);
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if a role of the caller manages every profile.
     */
    public boolean isManager(final Collection<String> callerRoles) {
        return anyOf(callerRoles, rules.managerRoles());
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if a role of the caller lists and revokes the API keys of every profile.
     */
    public boolean isKeyViewer(final Collection<String> callerRoles) {
        return anyOf(callerRoles, rules.keyViewerRoles());
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if a role of the caller opens closed accounts again besides the admin.
     */
    public boolean isRestorer(final Collection<String> callerRoles) {
        return anyOf(callerRoles, rules.restoreRoles());
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if the caller finds every profile by its complete id: a role of {@code idSearchRoles}.
     */
    public boolean searchesById(final Collection<String> callerRoles) {
        return anyOf(callerRoles, rules.idSearchRoles());
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return {@code true} if the caller reads every history entry: the admin or a role of
     *         {@code historyReadAllRoles}.
     */
    public boolean readsAllHistory(final Collection<String> callerRoles) {
        return isAdmin(callerRoles) || anyOf(callerRoles, rules.historyReadAllRoles());
    }

    /**
     * @param callerRoles the roles of the caller.
     * @return the visibilities of the manual history entries that the caller adds; empty if none (ADR-053).
     */
    public Set<HistoryVisibility> manualHistoryVisibilities(final Collection<String> callerRoles) {
        Set<HistoryVisibility> result = EnumSet.noneOf(HistoryVisibility.class);
        if (callerRoles != null) {
            callerRoles.stream().filter(Objects::nonNull).map(role -> rules.manualHistory().get(role))
                    .filter(Objects::nonNull).forEach(result::addAll);
        }
        return result;
    }

    private static boolean anyOf(final Collection<String> callerRoles, final Set<String> roles) {
        return callerRoles != null && callerRoles.stream().filter(Objects::nonNull).anyMatch(roles::contains);
    }

    /**
     * The extensions of the role policy of an application (ADR-056, ADR-064); every part is empty, {@code false}, or
     * {@code null} by default, which keeps the plain policy.
     *
     * @param selfService         the roles that the owner grants and revokes on the own profile.
     * @param resignable          the roles that the owner resigns from the own profile.
     * @param notOnOwn            the granting roles whose grants never apply to the own profile.
     * @param managerRoles        the roles that see and manage every profile, closed ones included, and reload its
     *                            roles; they grant nothing by this.
     * @param keyViewerRoles      the roles that list and revoke the API keys of every profile.
     * @param restoreRoles        the roles that open closed accounts again besides the admin.
     * @param idSearchRoles       the roles that find every profile by its complete id in the profile list.
     * @param ownerRestores       whether the owner opens the own closed account again.
     * @param baseRole            the fixed role of a new profile at its first web login; {@code null} for none.
     * @param publicProfiles      whether active, publicly visible profiles are visible to everyone.
     * @param historyReadAllRoles the roles that read every history entry besides the admin.
     * @param manualHistory       the visibilities of the manual history entries by the role that adds them.
     */
    @Builder
    @SuppressWarnings("java:S107") // the parts of the extensions of a policy
    public record Rules(Set<String> selfService, Set<String> resignable, Set<String> notOnOwn,
                        Set<String> managerRoles, Set<String> keyViewerRoles, Set<String> restoreRoles,
                        Set<String> idSearchRoles, boolean ownerRestores, String baseRole, boolean publicProfiles,
                        Set<String> historyReadAllRoles, Map<String, Set<HistoryVisibility>> manualHistory) {
        /** No extension. */
        public static final Rules NONE = Rules.builder().build();

        /**
         * Copies the sets; {@code null} stands for empty, a blank base role for none.
         */
        public Rules {
            selfService = copy(selfService);
            resignable = copy(resignable);
            notOnOwn = copy(notOnOwn);
            managerRoles = copy(managerRoles);
            keyViewerRoles = copy(keyViewerRoles);
            restoreRoles = copy(restoreRoles);
            idSearchRoles = copy(idSearchRoles);
            historyReadAllRoles = copy(historyReadAllRoles);
            baseRole = baseRole == null || baseRole.isBlank() ? null : baseRole;
            Map<String, Set<HistoryVisibility>> manual = new LinkedHashMap<>();
            if (manualHistory != null) {
                manualHistory.forEach((role, levels) -> manual.put(role, levels == null || levels.isEmpty()
                        ? Set.of() : Set.copyOf(EnumSet.copyOf(levels))));
            }
            manualHistory = Map.copyOf(manual);
        }

        private static Set<String> copy(final Set<String> roles) {
            return roles == null ? Set.of() : Set.copyOf(roles);
        }
    }
}
