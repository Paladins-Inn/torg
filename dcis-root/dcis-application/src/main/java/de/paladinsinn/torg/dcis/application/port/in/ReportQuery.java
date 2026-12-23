/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port: reading reports ({@link ReportVisibility}). A report that the caller may not see looks exactly like a
 * missing one. Deleted reports follow ADR-007 ({@link DeletedEntries}).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface ReportQuery {
    /**
     * Loads one report by its id; the stored report determines the faction (ADR-043).
     *
     * @param id               the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted report is returned too.
     * @param caller           the reader.
     * @return the report; empty if it does not exist, belongs to another or an unknown faction, is deleted, or the
     *         caller may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted reports and the caller may not see them.
     */
    Optional<Report> findByIdForRequest(UUID id, String requestedFaction, boolean includeDeleted,
                                        OperativeCaller caller);

    /**
     * Pages the reports of a faction that the caller may see, the latest date first: the report list and the reports
     * of a commander ({@link ReportFilter#ofCommander(UUID)}).
     *
     * @param faction the faction (tenant) slug.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader; must be signed in.
     * @return a page of the reports.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, names another commander without being a
     *                                        manager, or asks for deleted reports and may not see them.
     */
    Page<Report> search(String faction, ReportFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * Pages the reports an operative is registered for, the latest date first. The operative determines the faction
     * like {@link OperativeQuery#findByIdForRequest(UUID, String)}; its reports may belong to other factions. The
     * caller sees only the reports they may see; the owner of the operative sees all of them, an anonymous caller
     * none.
     *
     * @param operative        the id of the operative.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether deleted reports are listed too.
     * @param request          the requested page.
     * @param caller           the reader.
     * @return a page of the reports of the operative.
     * @throws OperativeNotFoundException     if the operative does not exist or belongs to another faction.
     * @throws OperativeAccessDeniedException if the request asks for deleted reports and the caller may not see them.
     */
    Page<OperativeReport> reportsOfOperative(UUID operative, String requestedFaction, boolean includeDeleted,
                                             PageRequest request, OperativeCaller caller);

    /**
     * Lists the registered operatives of a report in the order of their registration, with the data of their tiles.
     *
     * @param report           the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the reader.
     * @return the registered operatives.
     * @throws ReportNotFoundException if the report does not exist, belongs to another faction, is deleted, or the
     *                                 caller may not see it.
     */
    List<ParticipantTile> participants(UUID report, String requestedFaction, OperativeCaller caller);

    /**
     * The note to operatives that a report answers, for its tile at the right edge of the page of the report.
     *
     * @param report           the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the reader.
     * @return the note, without internal note for callers who may not see it; empty if the report answers none, or
     *         the caller may not see the report or the note.
     */
    Optional<NoteToOperatives> noteOfReport(UUID report, String requestedFaction, OperativeCaller caller);

    /**
     * The registered operatives of {@link #participants(UUID, String, OperativeCaller)}, deleted reports included on
     * request. Only {@code ADMIN}, {@code JUDGE}, and {@code ORGA} may ask for deleted reports (ADR-007,
     * {@link DeletedEntries}).
     *
     * @param report           the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted report is read too.
     * @param caller           the reader.
     * @return the registered operatives.
     * @throws ReportNotFoundException        if the report does not exist, belongs to another faction, is deleted
     *                                        without the request, or the caller may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted reports and the caller may not see them.
     */
    List<ParticipantTile> participants(UUID report, String requestedFaction, boolean includeDeleted,
                                       OperativeCaller caller);

    /**
     * The note of {@link #noteOfReport(UUID, String, OperativeCaller)}, of a deleted report too on request. Only
     * {@code ADMIN}, {@code JUDGE}, and {@code ORGA} may ask for deleted reports (ADR-007, {@link DeletedEntries}).
     *
     * @param report           the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted report is read too.
     * @param caller           the reader.
     * @return the note; empty if the report answers none, or the caller may not see the report or the note.
     * @throws OperativeAccessDeniedException if the request asks for deleted reports and the caller may not see them.
     */
    Optional<NoteToOperatives> noteOfReport(UUID report, String requestedFaction, boolean includeDeleted,
                                            OperativeCaller caller);

    /**
     * The narrow view of an active report for the registration of an operative: for signed-in callers with an active
     * operative of any faction (an operative of another faction registers tentatively), for the commander, and for the
     * managers. The commander is filled only for callers who may read the report.
     *
     * @param report           the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the caller.
     * @return the view; empty if the report does not exist, is deleted, belongs to another or an unknown faction, or
     *         the caller may not register for it.
     */
    Optional<RegistrationView> findForRegistration(UUID report, String requestedFaction, OperativeCaller caller);

    /**
     * Tells whether {@link ReportCommand#register} would register the operative now: the report is active, the
     * operative exists, is not retired, belongs to the caller (or the caller is the commander or a manager), and has no
     * registration yet, or a declined one and the caller is the commander or a manager.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param report           the id of the report.
     * @param operative        the id of the operative.
     * @param caller           the caller.
     * @return {@code true} if a registration would be created.
     */
    boolean mayRegister(String requestedFaction, UUID report, UUID operative, OperativeCaller caller);

    /**
     * The own operatives whose registration waits for the consent of the caller as their owner: the narrow page of a
     * report that the caller may not read yet offers their confirmation ({@link ReportVisibility#canConfirm}).
     *
     * @param report           the id of the report.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the caller.
     * @return the ids of the operatives of the caller with a tentative registration without the owner consent; empty
     *         if the report does not exist, is deleted, or belongs to another or an unknown faction.
     */
    Set<UUID> awaitingOwnerConsent(UUID report, String requestedFaction, OperativeCaller caller);
}
