/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;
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
 *     registration grants no reading. Only the managers and the commander confirm or decline a registration; the
 *     registration of an operative of another faction only the commander confirms.</li>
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
     * @param report       the report.
     * @param crossFaction {@code true} if the operative belongs to another faction than the report.
     * @param caller       the caller.
     * @return {@code true} if the caller may confirm the registration.
     */
    public static boolean canConfirm(final Report report, final boolean crossFaction, final OperativeCaller caller) {
        return crossFaction ? report.isCommandedBy(caller.profileId()) : canEdit(report, caller);
    }
}
