/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;

/**
 * Who may see and change reports (roles of the DCIS, RBAC and ABAC concepts).
 *
 * <ul>
 *     <li>{@code ORGA}, {@code JUDGE}, and {@code ADMIN} ({@link MissionVisibility#MANAGER_ROLES}) and the commander who
 *     handed in a report (its owner) manage the report.</li>
 *     <li>Users with the role {@value BriefingVisibility#COMMANDER_ROLE} and the managers hand in reports.</li>
 *     <li>A report is not public: besides the managers and the commander, only the handlers of operatives with a
 *     confirmed registration see it, together with its commander.</li>
 *     <li>A signed-in handler registers and unregisters their own operatives without reading the report: the
 *     commander hands the id of the report to the handlers (faction-participation). A tentative or declined
 *     registration grants no reading. The owner of the operative and the commander each consent to a registration,
 *     as for briefings ({@link BriefingVisibility}); {@code JUDGE} and {@code ADMIN} confirm and decline every
 *     registration, and {@code ORGA} never does.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class ReportVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ReportVisibility() {
    }

    /**
     * @param report the report.
     * @param caller the caller.
     * @return {@code true} for the commander of the report and the managers.
     */
    public static boolean canEdit(final Report report, final OperativeCaller caller) {
        return MissionVisibility.canManage(caller) || report.isCommandedBy(caller.profileId());
    }

    /**
     * @param report        the report.
     * @param ownsOperative {@code true} if the caller owns the rated operative.
     * @param caller        the caller.
     * @return {@code true} if the caller may see the personal rating of the operative: the commander, the managers,
     *         and the handler of the operative.
     */
    public static boolean canReadRating(final Report report, final boolean ownsOperative,
                                        final OperativeCaller caller) {
        return canEdit(report, caller) || (!caller.isAnonymous() && ownsOperative);
    }

    /**
     * @param report          the report.
     * @param handlesOperator {@code true} if the caller owns an operative with a confirmed registration for the report.
     * @param caller          the caller.
     * @return {@code true} if the caller may see the report and its commander.
     */
    public static boolean canRead(final Report report, final boolean handlesOperator, final OperativeCaller caller) {
        return canEdit(report, caller) || (!caller.isAnonymous() && handlesOperator);
    }

    /**
     * @param report    the report.
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} if the caller may register the operative for the report or remove its registration.
     */
    public static boolean canRegister(final Report report, final Operative operative, final OperativeCaller caller) {
        return canEdit(report, caller) || caller.owns(operative.getOwner());
    }

    /**
     * The rule of {@link BriefingVisibility#canConfirm}: confirming gives the consent of the side of the caller.
     *
     * @param report        the report.
     * @param member        the registration.
     * @param ownsOperative {@code true} if the caller owns the operative.
     * @param caller        the caller.
     * @return {@code true} if the caller may confirm the registration.
     */
    public static boolean canConfirm(final Report report, final OperativeReportDebrief member,
                                     final boolean ownsOperative, final OperativeCaller caller) {
        return BriefingVisibility.mayConfirm(report.isCommandedBy(caller.profileId()), ownsOperative,
                member.isOwnerConsent(), member.isCommanderConsent(),
                member.getStatus() == ParticipationStatus.DECLINED, caller);
    }

    /**
     * The rule of {@link BriefingVisibility#canLiftDecline}: the commander, {@code JUDGE}, and {@code ADMIN}.
     *
     * @param report the report.
     * @param caller the caller.
     * @return {@code true} if the caller may lift a decline of a registration for the report.
     */
    public static boolean canLiftDecline(final Report report, final OperativeCaller caller) {
        return BriefingVisibility.confirmsAlways(caller) || report.isCommandedBy(caller.profileId());
    }

    /**
     * The rule of {@link BriefingVisibility#canDecline}.
     *
     * @param report        the report.
     * @param member        the registration.
     * @param ownsOperative {@code true} if the caller owns the operative.
     * @param caller        the caller.
     * @return {@code true} if the caller may decline the registration.
     */
    public static boolean canDecline(final Report report, final OperativeReportDebrief member,
                                     final boolean ownsOperative, final OperativeCaller caller) {
        return BriefingVisibility.mayDecline(report.isCommandedBy(caller.profileId()), ownsOperative,
                member.isOwnerConsent(), caller);
    }
}
