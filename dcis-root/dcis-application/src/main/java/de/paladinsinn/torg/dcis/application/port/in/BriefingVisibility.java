/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;

import java.util.Set;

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
 *     <li>A handler registers and unregisters their own operatives. The owner of the operative and the commander each
 *     consent to a registration: whoever registers gives the consent of the own side, and the registration is
 *     confirmed when both sides consented. {@code JUDGE} and {@code ADMIN} confirm and decline every registration;
 *     {@code ORGA} never confirms or declines. The same rule applies across factions, with the acknowledgement of
 *     the mismatch.</li>
 *     <li>The debrief is seen by the managers, the commander, and the handlers of operatives with a confirmed
 *     registration.</li>
 *     <li>A personal rating in a debrief (success level and text of one operative) is seen by the managers, the
 *     commander, and the handler of the operative.</li>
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

    /** The roles that confirm and decline every registration, also across factions; {@code ORGA} never confirms. */
    public static final Set<String> CONFIRMING_ROLES = Set.of("JUDGE", "ADMIN");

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
     * @param briefing      the briefing.
     * @param ownsOperative {@code true} if the caller owns the rated operative.
     * @param caller        the caller.
     * @return {@code true} if the caller may see the personal rating of the operative: the commander, the managers,
     *         and the handler of the operative.
     */
    public static boolean canReadRating(final Briefing briefing, final boolean ownsOperative,
                                        final OperativeCaller caller) {
        return canEdit(briefing, caller) || (!caller.isAnonymous() && ownsOperative);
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
     * @param caller the caller.
     * @return {@code true} for the roles that confirm and decline every registration ({@link #CONFIRMING_ROLES}).
     */
    public static boolean confirmsAlways(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(CONFIRMING_ROLES::contains);
    }

    /**
     * Confirming gives the consent of the side of the caller: the owner of the operative or the commander. The side that
     * consented already is not asked again. {@code JUDGE} and {@code ADMIN} confirm every registration; {@code ORGA}
     * never confirms. Across factions the same rule applies; the service asks for the acknowledgement of the mismatch.
     * A declined registration is confirmed only by the commander, {@code JUDGE}, or {@code ADMIN}, who lift the decline.
     *
     * @param briefing      the briefing.
     * @param participant   the registration.
     * @param ownsOperative {@code true} if the caller owns the operative.
     * @param caller        the caller.
     * @return {@code true} if the caller may confirm the registration.
     */
    public static boolean canConfirm(final Briefing briefing, final OperativeParticipant participant,
                                     final boolean ownsOperative, final OperativeCaller caller) {
        return mayConfirm(briefing.isCommandedBy(caller.profileId()), ownsOperative, participant.isOwnerConsent(),
                participant.isCommanderConsent(), participant.getStatus() == ParticipationStatus.DECLINED, caller);
    }

    /**
     * The commander, {@code JUDGE}, and {@code ADMIN} decline every registration; the owner declines a registration
     * that waits for the consent of the owner. {@code ORGA} never declines. An owner who consented removes the
     * registration instead.
     *
     * @param briefing      the briefing.
     * @param participant   the registration.
     * @param ownsOperative {@code true} if the caller owns the operative.
     * @param caller        the caller.
     * @return {@code true} if the caller may decline the registration.
     */
    public static boolean canDecline(final Briefing briefing, final OperativeParticipant participant,
                                     final boolean ownsOperative, final OperativeCaller caller) {
        return mayDecline(briefing.isCommandedBy(caller.profileId()), ownsOperative, participant.isOwnerConsent(),
                caller);
    }

    /**
     * Only the commander, {@code JUDGE}, and {@code ADMIN} lift a decline: they register the operative again, remove the
     * declined registration, or confirm it. {@code ORGA} does not, although it manages the briefing.
     *
     * @param briefing the briefing.
     * @param caller   the caller.
     * @return {@code true} if the caller may lift a decline of a registration for the briefing.
     */
    public static boolean canLiftDecline(final Briefing briefing, final OperativeCaller caller) {
        return confirmsAlways(caller) || briefing.isCommandedBy(caller.profileId());
    }

    /**
     * The commander, {@code JUDGE}, and {@code ADMIN} block handlers from the briefing and lift the blocks (ADR-056);
     * they also read the blocked handlers. {@code ORGA} does not.
     *
     * @param briefing the briefing.
     * @param caller   the caller.
     * @return {@code true} if the caller may manage the handler blocks of the briefing.
     */
    public static boolean canBlockHandlers(final Briefing briefing, final OperativeCaller caller) {
        return canLiftDecline(briefing, caller);
    }

    /**
     * The rule of {@link #canConfirm}, shared with the reports. Only the commander, {@code JUDGE}, and {@code ADMIN}
     * lift a decline; the owner of a declined registration gives no consent.
     */
    static boolean mayConfirm(final boolean commands, final boolean ownsOperative, final boolean ownerConsent,
                              final boolean commanderConsent, final boolean declined, final OperativeCaller caller) {
        if (declined) {
            return confirmsAlways(caller) || commands;
        }
        return confirmsAlways(caller) || (ownsOperative && !ownerConsent) || (commands && !commanderConsent);
    }

    /** The rule of {@link #canDecline}, shared with the reports. */
    static boolean mayDecline(final boolean commands, final boolean ownsOperative, final boolean ownerConsent,
                              final OperativeCaller caller) {
        return confirmsAlways(caller) || commands || (ownsOperative && !ownerConsent);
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
