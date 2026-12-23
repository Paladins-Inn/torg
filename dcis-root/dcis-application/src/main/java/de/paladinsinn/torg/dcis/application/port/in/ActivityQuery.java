/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: the common list of the briefings and reports of an operative or a commander, the latest date first,
 * for the one tab of activities on their pages. It shows exactly what {@link BriefingQuery} and {@link ReportQuery}
 * show the caller.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface ActivityQuery {
    /**
     * @param operative        the id of the operative.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether deleted briefings and reports are listed too.
     * @param request          the requested page.
     * @param caller           the reader.
     * @return a page of the briefings and reports of the operative.
     * @throws OperativeNotFoundException     if the operative does not exist or belongs to another faction.
     * @throws OperativeAccessDeniedException if the request asks for deleted entries and the caller may not see them.
     */
    Page<Activity> activitiesOfOperative(UUID operative, String requestedFaction, boolean includeDeleted,
                                         PageRequest request, OperativeCaller caller);

    /**
     * The briefings of {@link #activitiesOfOperative(UUID, String, boolean, PageRequest, OperativeCaller)} in a range
     * of time, without reports and without deleted briefings, the earliest date first: the calendar of the operative.
     *
     * @param operative        the id of the operative.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param from             the start of the range (inclusive).
     * @param to               the end of the range (exclusive).
     * @param caller           the reader.
     * @return the briefings of the operative in the range.
     * @throws OperativeNotFoundException if the operative does not exist or belongs to another faction.
     */
    List<Activity> briefingsOfOperative(UUID operative, String requestedFaction, OffsetDateTime from,
                                        OffsetDateTime to, OperativeCaller caller);

    /**
     * @param faction   the faction (tenant) slug.
     * @param commander the id of the user profile of the commander.
     * @param request   the requested page.
     * @param caller    the reader; the commander themself or a manager.
     * @return a page of the active briefings and reports of the commander in the faction.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or neither the commander nor a manager.
     */
    Page<Activity> activitiesOfCommander(String faction, UUID commander, PageRequest request,
                                         OperativeCaller caller);

    /**
     * The activities of {@link #activitiesOfCommander(String, UUID, PageRequest, OperativeCaller)}, the deleted ones
     * included on request. A commander lists the own deleted briefings and reports (exception of ADR-007,
     * {@link DeletedEntries#requireOwnOrManager}); the managers list all of them.
     *
     * @param faction        the faction (tenant) slug.
     * @param commander      the id of the user profile of the commander.
     * @param includeDeleted whether deleted briefings and reports are listed too.
     * @param request        the requested page.
     * @param caller         the reader; the commander themself or a manager.
     * @return a page of the briefings and reports of the commander in the faction.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or neither the commander nor a manager.
     */
    Page<Activity> activitiesOfCommander(String faction, UUID commander, boolean includeDeleted,
                                         PageRequest request, OperativeCaller caller);

    /**
     * The briefings of {@link #activitiesOfCommander(String, UUID, boolean, PageRequest, OperativeCaller)} alone: the
     * briefings for which the user profile is the commander, the latest date first.
     *
     * @param faction        the faction (tenant) slug.
     * @param commander      the id of the user profile of the commander.
     * @param includeDeleted whether deleted briefings are listed too.
     * @param request        the requested page.
     * @param caller         the reader; the commander themself or a manager.
     * @return a page of the briefings of the commander in the faction.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or neither the commander nor a manager.
     */
    Page<Activity> briefingsOfCommander(String faction, UUID commander, boolean includeDeleted, PageRequest request,
                                        OperativeCaller caller);

    /**
     * The active briefings of a commander in a range of time, the earliest date first: the calendar of the Missions
     * tab of the user profile. The same callers as for
     * {@link #briefingsOfCommander(String, UUID, boolean, PageRequest, OperativeCaller)} read it.
     *
     * @param faction   the faction (tenant) slug.
     * @param commander the id of the user profile of the commander.
     * @param from      the start of the range (inclusive).
     * @param to        the end of the range (exclusive).
     * @param caller    the reader; the commander themself or a manager.
     * @return the briefings of the commander in the faction and the range.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or neither the commander nor a manager.
     */
    List<Activity> briefingsOfCommander(String faction, UUID commander, OffsetDateTime from, OffsetDateTime to,
                                        OperativeCaller caller);

    /**
     * The reports of {@link #activitiesOfCommander(String, UUID, boolean, PageRequest, OperativeCaller)} alone: the
     * reports for which the user profile is the commander, the latest date first.
     *
     * @param faction        the faction (tenant) slug.
     * @param commander      the id of the user profile of the commander.
     * @param includeDeleted whether deleted reports are listed too.
     * @param request        the requested page.
     * @param caller         the reader; the commander themself or a manager.
     * @return a page of the reports of the commander in the faction.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or neither the commander nor a manager.
     */
    Page<Activity> reportsOfCommander(String faction, UUID commander, boolean includeDeleted, PageRequest request,
                                      OperativeCaller caller);

    /**
     * The name of a commander for the heading of the page of the commander. Only the commander themself and the
     * managers read it, like the activities of the commander; the name of the user profile is shown whether the
     * profile is publicly visible or not, because these readers see the commander of every briefing and report.
     *
     * @param commander the id of the user profile of the commander.
     * @param caller    the reader; the commander themself or a manager.
     * @return the name of the user profile; empty if there is no such profile.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or neither the commander nor a manager.
     */
    Optional<String> commanderName(UUID commander, OperativeCaller caller);
}
