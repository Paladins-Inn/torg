/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Arbitration;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who may see and change arbitrations (ADR-060; roles of the DCIS, RBAC and ABAC concepts).
 *
 * <ul>
 *     <li>{@code JUDGE} and {@code ADMIN} read every arbitration. The parties and the user who started an arbitration
 *     read it as well. Nobody else does.</li>
 *     <li>The preceding judge and {@code ADMIN} edit, conclude, and restore an arbitration. Only {@code ADMIN} deletes
 *     an arbitration and assigns its judge by hand.</li>
 *     <li>Every {@code JUDGE} and {@code ADMIN} adds and removes entries of the arbitration-blocklist of every
 *     arbitration; this grants no other right on the arbitration.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.2.0
 */
public final class ArbitrationVisibility {
    /** The role of the judges. */
    public static final String JUDGE_ROLE = "JUDGE";
    /** The role of the admins. */
    public static final String ADMIN_ROLE = "ADMIN";
    /** The roles that read every arbitration and manage the arbitration-blocklist. */
    public static final Set<String> MANAGER_ROLES = Set.of(JUDGE_ROLE, ADMIN_ROLE);

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ArbitrationVisibility() {
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code JUDGE} and {@code ADMIN}.
     */
    public static boolean readsAll(final OperativeCaller caller) {
        return !caller.isAnonymous() && caller.roles().stream().anyMatch(MANAGER_ROLES::contains);
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ADMIN}.
     */
    public static boolean isAdmin(final OperativeCaller caller) {
        return !caller.isAnonymous() && caller.roles().contains(ADMIN_ROLE);
    }

    /**
     * @param arbitration the arbitration.
     * @param caller      the caller.
     * @return {@code true} for the managers, the parties, and the user who started the arbitration.
     */
    public static boolean canRead(final Arbitration arbitration, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            return false;
        }
        return readsAll(caller) || arbitration.isParty(caller.profileId())
                || arbitration.isStartedBy(caller.profileId());
    }

    /**
     * The names of the participants that the page of the arbitration shows: the parties, the user who started the
     * arbitration, and the preceding judge. Every reader of the arbitration sees them, whatever the visibility of the user
     * profiles. A former participant is not among them.
     *
     * @param arbitration the arbitration.
     * @param caller      the reader.
     * @return the known names by the ids of the user profiles; empty if the caller does not read the arbitration.
     */
    public static Map<UUID, String> participantNames(final Arbitration arbitration, final OperativeCaller caller) {
        Map<UUID, String> names = new HashMap<>();
        if (canRead(arbitration, caller)) {
            arbitration.getParties().forEach(party -> put(names, party.getProfile(), party.getName()));
            put(names, arbitration.getStartedBy(), arbitration.getStartedByName());
            put(names, arbitration.getJudge(), arbitration.getJudgeName());
        }
        return names;
    }

    private static void put(final Map<UUID, String> names, final UUID profile, final String name) {
        if (name != null && !name.isBlank()) {
            names.put(profile, name);
        }
    }

    /**
     * @param arbitration the arbitration.
     * @param caller      the caller.
     * @return {@code true} for {@code ADMIN} and for the preceding judge who holds the role {@code JUDGE}; they edit,
     *         conclude, and restore the arbitration.
     */
    public static boolean canEdit(final Arbitration arbitration, final OperativeCaller caller) {
        return isAdmin(caller) || (!caller.isAnonymous() && caller.roles().contains(JUDGE_ROLE)
                && arbitration.isPresidedBy(caller.profileId()));
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ADMIN}: only an admin deletes an arbitration and assigns its judge by hand.
     */
    public static boolean canDeleteOrAssign(final OperativeCaller caller) {
        return isAdmin(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code JUDGE} and {@code ADMIN}, who manage the arbitration-blocklist.
     */
    public static boolean canManageBlocklist(final OperativeCaller caller) {
        return readsAll(caller);
    }
}
