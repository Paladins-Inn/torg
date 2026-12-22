/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading notes to operatives ({@link NoteToOperativesVisibility}). A note that the caller may not see
 * looks exactly like a missing one. Callers who are neither {@code ORGA}, {@code JUDGE}, nor {@code ADMIN} get the
 * note without its internal note. Deleted notes follow ADR-007 ({@link DeletedEntries}).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface NoteToOperativesQuery {
    /**
     * Loads one note by its id; the stored note determines the factions (ADR-043).
     *
     * @param id               the id of the note.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted note is returned too.
     * @param caller           the reader.
     * @return the note; empty if it does not exist, is not assigned to the named faction, is deleted, or the caller
     *         may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted notes and the caller may not see them.
     */
    Optional<NoteToOperatives> findByIdForRequest(UUID id, String requestedFaction, boolean includeDeleted,
                                                  OperativeCaller caller);

    /**
     * Pages the notes of a faction that the caller may see, the latest publish date first.
     *
     * @param faction the faction (tenant) slug.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader; a manager, a commander, or a handler of an operative of the faction.
     * @return a page of the notes.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller may not see the notes of the faction, or asks for deleted
     *                                        notes and may not see them.
     */
    Page<NoteToOperatives> search(String faction, NoteToOperativesFilter filter, PageRequest request,
                                  OperativeCaller caller);

    /**
     * Lists the notes that a report of the faction may answer on the day of the report: the active notes of the faction
     * that the caller may see and that are active on that day ({@link NoteToOperatives#isActiveOn}), the latest
     * publish date first. The UI and the REST API offer exactly these notes, and the report use cases accept only
     * them. A caller who may not read the notes of the faction gets none.
     *
     * @param faction the faction (tenant) slug.
     * @param date    the date of the report; {@code null} for now.
     * @param caller  the reader.
     * @return the selectable notes.
     * @throws UnknownFactionException if the faction is not known.
     */
    List<NoteToOperatives> selectableForReport(String faction, OffsetDateTime date, OperativeCaller caller);

    /**
     * Pages the reports that answer a note and that the caller may see, the latest date first: the tab of the reports
     * on the page of the note. With {@code includeDeleted}, a commander gets the own deleted reports in a narrow list
     * view without team and note (exception of ADR-007, {@link DeletedEntries#requireOwnOrManager}); the managers get
     * all deleted reports.
     *
     * @param note             the id of the note.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether deleted reports are listed too.
     * @param request          the requested page.
     * @param caller           the reader.
     * @return a page of the reports of the note.
     * @throws NoteToOperativesNotFoundException if the note does not exist, is deleted, or the caller may not see it.
     * @throws OperativeAccessDeniedException    if the request asks for deleted reports and the caller is anonymous.
     */
    Page<Report> reportsOfNote(UUID note, String requestedFaction, boolean includeDeleted, PageRequest request,
                               OperativeCaller caller);

    /**
     * Prepares a new, not yet persisted note (e.g. for an input form): assigned to the faction, published and starting
     * now, with the default period.
     *
     * @param faction the faction (tenant) slug; {@code null} for none.
     * @return the draft of the note.
     */
    NoteToOperatives newNote(String faction);
}
