/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;

import java.util.Set;

/**
 * Who may see and change decision points and faction XP balances (ADR-062, RBAC concept).
 * <ul>
 *     <li>{@code ORGA} and {@code ADMIN} create, change, delete, restore, and rate decision points.</li>
 *     <li>{@code JUDGE} reads everything: unrated and deleted decision points, all lists, and the assigned notes to
 *     operatives; {@code JUDGE} changes no decision point.</li>
 *     <li>{@code JUDGE}, {@code ORGA}, and {@code ADMIN} set the XP balance of a faction.</li>
 *     <li>Every other caller, anonymous ones included, sees only rated decision points that are not deleted: their data,
 *     the evaluation numbers, the XP of the factions, and the published missions among the assigned missions. The lists
 *     of reports, debrief and report rows, operatives, and notes to operatives stay hidden; the links to the notes to
 *     operatives are secret.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.1.1
 */
public final class DecisionPointVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private DecisionPointVisibility() {
    }

    /** The roles that read every decision point and every list of its evaluation. */
    public static final Set<String> READ_ALL_ROLES = Set.of("ADMIN", "JUDGE", "ORGA");

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA} and {@code ADMIN}: they create, change, delete, restore, and rate decision
     *         points.
     */
    public static boolean canManage(final OperativeCaller caller) {
        return caller.isPrivileged();
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}: they read unrated and deleted decision
     *         points and every list of the evaluation.
     */
    public static boolean canReadAll(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(READ_ALL_ROLES::contains);
    }

    /**
     * @param point  the decision point.
     * @param caller the caller.
     * @return {@code true} if the caller reads every decision point, or the point is rated and not deleted.
     */
    public static boolean canRead(final DecisionPoint point, final OperativeCaller caller) {
        return canReadAll(caller) || point.isPublic();
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller sees the assigned reports, the debrief and report rows, their operatives, and
     *         the secret links to the notes to operatives.
     */
    public static boolean canSeeAssignments(final OperativeCaller caller) {
        return canReadAll(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} if the caller sees the unpublished missions among the assigned missions.
     */
    public static boolean canSeeUnpublishedMissions(final OperativeCaller caller) {
        return MissionVisibility.canManage(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code JUDGE}, {@code ORGA}, and {@code ADMIN}: they set the XP balance of a faction.
     */
    public static boolean canChangeXp(final OperativeCaller caller) {
        return canReadAll(caller);
    }
}
