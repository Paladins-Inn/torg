/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;

import java.util.Set;
import java.util.UUID;

/**
 * Driving port: changing notes to operatives. Only {@code ORGA} and {@code ADMIN} change notes
 * ({@link NoteToOperativesVisibility#canManage}). Every change writes its history entry after the commit of the
 * change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface NoteToOperativesCommand {
    /**
     * Creates a note from a draft; id, version, and timestamps are new.
     *
     * @param note         the draft of the note.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created note to operatives}.
     * @param caller       the caller; {@code ORGA} or {@code ADMIN}.
     * @return the created note.
     * @throws OperativeAccessDeniedException    if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws InvalidNoteToOperativesException if the note violates the rules or names an unknown faction.
     */
    NoteToOperatives create(NoteToOperatives note, String historyEntry, OperativeCaller caller);

    /**
     * Changes the details and the factions of a note; the factions of the changes replace the stored factions.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the note.
     * @param changes          the changed note; the last save wins.
     * @param shown            what the form showed.
     * @param historyEntry     the text of the history entry; {@code null} or blank for the default text.
     * @param caller           the caller; {@code ORGA} or {@code ADMIN}.
     * @return the changed note.
     * @throws NoteToOperativesNotFoundException if the note does not exist, is deleted, or is not assigned to the
     *                                           named faction.
     * @throws OperativeAccessDeniedException    if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws ConcurrentChangeException         if the note got another publish date since the user opened
     *                                           the form, or if somebody else saves it at the same moment.
     * @throws InvalidNoteToOperativesException if the note violates the rules or names an unknown faction.
     */
    NoteToOperatives update(String requestedFaction, UUID id, NoteToOperatives changes, NoteToOperativesShown shown, String historyEntry,
                            OperativeCaller caller);

    /**
     * Assigns a note to further factions; the factions it is assigned to already stay
     * (faction-assign-notes-to-operatives).
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the note.
     * @param factions         the slugs of the factions to add.
     * @param caller           the caller; {@code ORGA} or {@code ADMIN}.
     * @return the changed note.
     * @throws NoteToOperativesNotFoundException if the note does not exist, is deleted, or is not assigned to the
     *                                           named faction.
     * @throws OperativeAccessDeniedException    if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws InvalidNoteToOperativesException if one of the factions is not known; then none is assigned.
     */
    NoteToOperatives assignFactions(String requestedFaction, UUID id, Set<String> factions, OperativeCaller caller);

    /**
     * Deletes a note (soft delete); content, factions, and reports stay. Does nothing if the note does not exist or is
     * deleted already.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the note.
     * @param caller           the caller; {@code ORGA} or {@code ADMIN}.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     */
    void delete(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Restores a deleted note; an active note stays unchanged.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the note.
     * @param caller           the caller; {@code ORGA} or {@code ADMIN}.
     * @return the restored note.
     * @throws NoteToOperativesNotFoundException if the note does not exist or is not assigned to the named faction.
     * @throws OperativeAccessDeniedException    if the caller is neither {@code ORGA} nor {@code ADMIN}.
     */
    NoteToOperatives restore(String requestedFaction, UUID id, OperativeCaller caller);
}
