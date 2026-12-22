/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;

/**
 * Who may see and change briefings and debriefs (roles of the DCIS, RBAC and ABAC concepts).
 *
 * <ul>
 *     <li>{@code ORGA}, {@code JUDGE}, and {@code ADMIN} ({@link MissionVisibility#MANAGER_ROLES}) and the commander of
 *     a briefing manage the briefing and its debrief.</li>
 *     <li>Users with the role {@value #COMMANDER_ROLE} and the managers create briefings; the creator is the
 *     commander.</li>
 *     <li>Signed-in users see the briefings of published missions. A handler sees the briefings that one of their
 *     operatives is registered for; a declined registration grants nothing. A handler registers only for a briefing
 *     that the handler can see.</li>
 *     <li>The commander is personal data: only the managers, the commander, and the handlers of registered operatives
 *     see it.</li>
 *     <li>A handler registers and unregisters their own operatives. Only the managers and the commander confirm or
 *     decline a registration; the registration of an operative of another faction only the commander confirms.</li>
 *     <li>The debrief is seen by the managers, the commander, and the handlers of operatives with a confirmed
 *     registration.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class BriefingVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private BriefingVisibility() {
    }

    /** The role of the commanders (game masters), who create briefings. */
    public static final String COMMANDER_ROLE = "COMMANDER";

    /**
     * @param caller the caller.
     * @return {@code true} for the role {@value #COMMANDER_ROLE} and the managers.
     */
    public static boolean canCreate(final OperativeCaller caller) {
        return MissionVisibility.canManage(caller) || caller.roles().contains(COMMANDER_ROLE);
    }

    /**
     * @param briefing the briefing.
     * @param caller   the caller.
     * @return {@code true} for the commander of the briefing and the managers.
     */
    public static boolean canEdit(final Briefing briefing, final OperativeCaller caller) {
        return MissionVisibility.canManage(caller) || briefing.isCommandedBy(caller.profileId());
    }

    /**
     * @param briefing           the briefing.
     * @param mission            the mission of the briefing.
     * @param handlesParticipant {@code true} if the caller owns an operative registered for the briefing.
     * @param caller             the caller.
     * @return {@code true} if the caller may see the briefing.
     */
    public static boolean canRead(final Briefing briefing, final Mission mission, final boolean handlesParticipant,
                                  final OperativeCaller caller) {
        return canEdit(briefing, caller)
                || (!caller.isAnonymous() && (handlesParticipant || mission.isPublished()));
    }

    /**
     * @param briefing           the briefing.
     * @param handlesParticipant {@code true} if the caller owns an operative registered for the briefing.
     * @param caller             the caller.
     * @return {@code true} if the caller may see the commander of the briefing.
     */
    public static boolean canSeeCommander(final Briefing briefing, final boolean handlesParticipant,
                                          final OperativeCaller caller) {
        return canEdit(briefing, caller) || (!caller.isAnonymous() && handlesParticipant);
    }

    /**
     * @param briefing  the briefing.
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} if the caller may register the operative for the briefing or remove its registration.
     */
    public static boolean canRegister(final Briefing briefing, final Operative operative,
                                      final OperativeCaller caller) {
        return canEdit(briefing, caller) || caller.owns(operative.getOwner());
    }

    /**
     * Only the commander lets an operative of another faction take part: the faction rule of the briefing
     * (faction-participation-approval).
     *
     * @param briefing     the briefing.
     * @param crossFaction {@code true} if the operative belongs to another faction than the briefing.
     * @param caller       the caller.
     * @return {@code true} if the caller may confirm the registration.
     */
    public static boolean canConfirm(final Briefing briefing, final boolean crossFaction,
                                     final OperativeCaller caller) {
        return crossFaction ? briefing.isCommandedBy(caller.profileId()) : canEdit(briefing, caller);
    }

    /**
     * @param briefing        the briefing of the debrief.
     * @param handlesOperator {@code true} if the caller owns an operative that took part in the briefing.
     * @param caller          the caller.
     * @return {@code true} if the caller may see the debrief.
     */
    public static boolean canReadDebrief(final Briefing briefing, final boolean handlesOperator,
                                         final OperativeCaller caller) {
        return canEdit(briefing, caller) || (!caller.isAnonymous() && handlesOperator);
    }
}
