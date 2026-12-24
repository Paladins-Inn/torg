/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Mission;

import java.util.Set;

/**
 * Who may see and change missions (roles of the DCIS, RBAC concept).
 *
 * <ul>
 *     <li>Only {@code ORGA} and {@code ADMIN} create missions; a mission has at least one faction.</li>
 *     <li>{@code ORGA}, {@code JUDGE}, and {@code ADMIN} manage missions: they change and restore them, assign them to
 *     factions, and see unpublished missions.</li>
 *     <li>Only {@code ORGA} and {@code ADMIN} delete missions (soft delete); {@code JUDGE} does not.</li>
 *     <li>Everybody, anonymous callers included, sees published missions.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class MissionVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private MissionVisibility() {
    }

    /** The roles that manage missions, briefings, and debriefs and see all of them. */
    public static final Set<String> MANAGER_ROLES = Set.of("ADMIN", "JUDGE", "ORGA");

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}.
     */
    public static boolean canManage(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(MANAGER_ROLES::contains);
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA} and {@code ADMIN}: they create missions.
     */
    public static boolean canCreate(final OperativeCaller caller) {
        return caller.isPrivileged();
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA} and {@code ADMIN}: they delete missions (soft delete).
     */
    public static boolean canDelete(final OperativeCaller caller) {
        return caller.isPrivileged();
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}.
     */
    public static boolean canAssignFactions(final OperativeCaller caller) {
        return canManage(caller);
    }

    /**
     * @param mission the mission.
     * @param caller  the caller.
     * @return {@code true} if the mission is published or the caller manages missions.
     */
    public static boolean canRead(final Mission mission, final OperativeCaller caller) {
        return mission.isPublished() || canManage(caller);
    }
}
