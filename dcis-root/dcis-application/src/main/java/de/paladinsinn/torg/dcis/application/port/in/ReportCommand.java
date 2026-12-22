/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;

import java.util.UUID;

/**
 * Driving port: changing reports, the registrations of operatives, and their debriefs ({@link ReportVisibility}).
 * Every change writes its history entry in the transaction of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface ReportCommand {
    /**
     * Hands in a report from a draft: name, faction, the optional note to operatives it answers, date, and success.
     * The caller becomes the commander; id, version, timestamps, and the team are new. The faction is exactly one
     * known faction.
     *
     * @param report       the draft of the report.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created report}.
     * @param caller       the caller; a commander or a manager.
     * @return the created report.
     * @throws OperativeAccessDeniedException if the caller may not hand in reports.
     * @throws InvalidReportException         if the report violates the rules, the faction is not known, or the note is
     *                                        unknown, invisible to the caller, or not assigned to the faction.
     */
    Report create(Report report, String historyEntry, OperativeCaller caller);

    /**
     * Changes name, faction, note, date, and success of a report; commander and team stay.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the report.
     * @param changes          the changed report; its version is the version the user opened ({@code null} skips the
     *                         check).
     * @param historyEntry     the text of the history entry; {@code null} or blank for {@code Modified report}.
     * @param caller           the caller; the commander or a manager.
     * @return the changed report.
     * @throws ReportNotFoundException        if the report does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the report.
     * @throws ConcurrentChangeException      if the report has changed since the user opened it.
     * @throws InvalidReportException         if the report violates the rules or the faction is not known.
     */
    Report update(String requestedFaction, UUID id, Report changes, String historyEntry, OperativeCaller caller);

    /**
     * Deletes a report (soft delete). Does nothing if the report does not exist or is deleted already.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the report.
     * @param caller           the caller; the commander or a manager.
     * @throws OperativeAccessDeniedException if the caller may not change the report.
     */
    void delete(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Restores a deleted report; an active report stays unchanged.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the report.
     * @param caller           the caller; the commander or a manager.
     * @return the restored report.
     * @throws ReportNotFoundException        if the report does not exist or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the report.
     */
    Report restore(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Registers an operative for a report; the registration is tentative, also for an operative of another faction.
     * A registration that exists already stays unchanged. A declined registration only the commander or a manager
     * registers again. A handler registers without reading the report; a caller who may not read the report gets only
     * its id, version, faction, and the entry of the operative.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param report           the id of the report.
     * @param operative        the id of the operative.
     * @param caller           the caller; the signed-in handler (owner) of the operative, the commander, or a manager.
     * @return the changed report.
     * @throws ReportNotFoundException        if the report does not exist, is deleted, or belongs to another faction.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws OperativeAccessDeniedException if the caller may not register the operative.
     * @throws InvalidReportException         if the operative is retired or its registration was declined.
     */
    Report register(String requestedFaction, UUID report, UUID operative, OperativeCaller caller);

    /**
     * Confirms the registration of an operative: the operative is recorded as an operator of the report. The
     * registration of an operative of another faction only the commander confirms, and only with the explicit approval
     * of the faction mismatch.
     *
     * @param requestedFaction            the faction (tenant) slug named by the request; {@code null} if it names
     *                                    none.
     * @param report                      the id of the report.
     * @param operative                   the id of the operative.
     * @param factionMismatchAcknowledged {@code true} if the commander reviewed the note on the faction mismatch and
     *                                    approves the participation despite it.
     * @param caller                      the caller; the commander or, for an operative of the faction of the report,
     *                                    a manager.
     * @return the changed report.
     * @throws ReportNotFoundException        if the report does not exist, is deleted, or belongs to another faction.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws OperativeAccessDeniedException if the caller may not confirm the registration.
     * @throws InvalidReportException         if the operative is not registered, or the faction mismatch is not
     *                                        approved.
     */
    Report confirm(String requestedFaction, UUID report, UUID operative, boolean factionMismatchAcknowledged,
                   OperativeCaller caller);

    /**
     * Declines the registration of an operative: its handler cannot register it again for this report.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param report           the id of the report.
     * @param operative        the id of the operative.
     * @param caller           the caller; the commander or a manager.
     * @return the changed report.
     * @throws ReportNotFoundException        if the report does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not decline the registration.
     * @throws InvalidReportException         if the operative is not registered.
     */
    Report decline(String requestedFaction, UUID report, UUID operative, OperativeCaller caller);

    /**
     * Removes the registration of an operative together with its debrief. The handler cannot remove a declined
     * registration, so the block of the commander stays.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param report           the id of the report.
     * @param operative        the id of the operative.
     * @param caller           the caller; the handler (owner) of the operative, the commander, or a manager.
     * @return the changed report.
     * @throws ReportNotFoundException        if the report does not exist, is deleted, or belongs to another faction.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws OperativeAccessDeniedException if the caller may not remove the registration.
     * @throws InvalidReportException         if the operative is not registered, or a handler removes a declined
     *                                        registration.
     */
    Report unregister(String requestedFaction, UUID report, UUID operative, OperativeCaller caller);

    /**
     * Writes the debrief of one operative of the report: the description of its performance and its success. Only an
     * operative with a confirmed registration gets a debrief.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param report           the id of the report.
     * @param operative        the id of the operative.
     * @param description      the description of the performance; mandatory.
     * @param success          the success level of the operative; mandatory.
     * @param caller           the caller; the commander or a manager.
     * @return the changed report.
     * @throws ReportNotFoundException        if the report does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the report.
     * @throws InvalidReportException         if the operative has no confirmed registration, or description or success
     *                                        are missing or too long.
     */
    Report debrief(String requestedFaction, UUID report, UUID operative, String description, ReportSuccess success,
                   OperativeCaller caller);
}
