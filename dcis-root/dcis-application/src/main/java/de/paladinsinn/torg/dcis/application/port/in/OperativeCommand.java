/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.UUID;

/**
 * Driving port: changing operatives.
 */
public interface OperativeCommand {
    /**
     * Saves an operative.
     *
     * <p>Only the owner (checked against the submitted and the stored operative) or a privileged caller (ORGA,
     * ADMIN) may save an operative. Players may only change the
     * name of an existing operative; new operatives of players start without XP, money, and notes.</p>
     *
     * @param operative the operative to save.
     * @param caller    the caller saving the operative.
     * @return the saved operative.
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws InvalidOperativeException       if the operative violates the naming rules.
     * @throws OperativePseudonymizedException if the stored operative is pseudonymized and retired (ADR-041).
     * @throws ConcurrentChangeException       if the operative carries a version and the stored one differs, or if
     *                                         another user changed it while it was saved.
     */
    Operative save(Operative operative, OperativeCaller caller);

    /**
     * Retires the stored state of an operative and persists the retirement.
     *
     * @param operative the operative to retire.
     * @param caller    the caller retiring the operative; must own it or be privileged (ORGA, ADMIN).
     * @return the retired operative.
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws OperativePseudonymizedException if the stored operative is pseudonymized and retired (ADR-041).
     */
    Operative retire(Operative operative, OperativeCaller caller);

    /**
     * Deletes an operative by pseudonymizing it (its owner and its registrations are kept); does nothing if it does not exist.
     *
     * @param operative the operative to delete.
     * @param caller    the caller deleting the operative; must own it or be JUDGE or ADMIN (ADR-041).
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws OperativePseudonymizedException if the operative is pseudonymized and retired already (ADR-041).
     */
    void delete(Operative operative, OperativeCaller caller);

    /**
     * Saves an operative of a faction.
     *
     * <p>New operatives get the faction; a new operative of a player belongs to the user profile of the player.
     * Existing ones must exist in the faction and keep their stored faction and owner. Players may only change name,
     * description, cosm, occupation and portrait; privileged callers everything else.</p>
     *
     * @param faction   the faction (tenant) slug.
     * @param operative the operative to save.
     * @param caller    the caller saving the operative.
     * @return the saved operative.
     * @throws UnknownFactionException         if the faction is not known.
     * @throws OperativeNotFoundException      if the operative belongs to another faction.
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws InvalidOperativeException       if the operative violates the rules.
     * @throws OperativePseudonymizedException if the stored operative is pseudonymized and retired (ADR-041).
     */
    Operative save(String faction, Operative operative, OperativeCaller caller);

    /**
     * Saves an operative of a faction like {@link #save(String, Operative, OperativeCaller)} and writes the history
     * entry of the change with the text of the user (ADR-053).
     *
     * @param faction      the faction (tenant) slug.
     * @param operative    the operative to save.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text
     *                     ({@code Created operative} or {@code Modified operative}).
     * @param caller       the caller saving the operative.
     * @return the saved operative.
     * @throws UnknownFactionException         if the faction is not known.
     * @throws OperativeNotFoundException      if the operative belongs to another faction.
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws InvalidOperativeException       if the operative violates the rules or the text is too long.
     * @throws OperativePseudonymizedException if the stored operative is pseudonymized and retired (ADR-041).
     * @throws ConcurrentChangeException       if the operative carries a version and the stored one differs (the user
     *                                         opened an older state), or if another user changed it while it was saved.
     *                                         An operative without version is compared with the state the use case
     *                                         reads.
     */
    Operative save(String faction, Operative operative, String historyEntry, OperativeCaller caller);

    /**
     * Retires an operative of a faction.
     *
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @param caller  the caller; must own the operative or be privileged (ORGA, ADMIN).
     * @return the retired operative.
     * @throws OperativeNotFoundException      if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws OperativePseudonymizedException if the stored operative is pseudonymized and retired (ADR-041).
     */
    Operative retire(String faction, UUID id, OperativeCaller caller);

    /**
     * Reactivates a retired operative of a faction, so it can be registered for briefings and reports again, and
     * writes the history entry {@code Restored operative} (ADR-053). A pseudonymized operative becomes a normal
     * operative of its owner again, with its pseudonym; the removed data is not restored (ADR-041). An active operative stays as it is, and no
     * entry is written.
     *
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @param caller  the caller; must own the operative or be JUDGE or ADMIN (ADR-041).
     * @return the active operative.
     * @throws OperativeNotFoundException     if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     */
    Operative reactivate(String faction, UUID id, OperativeCaller caller);

    /**
     * Pseudonymizes (and retires) an operative of a faction and deletes its uploaded portrait. The operative stays
     * assigned to its owner. Its history stays, but the texts that the owner typed into it are erased (ADR-041).
     *
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @param caller  the caller; must own the operative or be JUDGE or ADMIN (ADR-041).
     * @return the pseudonymized operative.
     * @throws OperativeNotFoundException      if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException  if the caller may not change the operative.
     * @throws OperativePseudonymizedException if the operative is pseudonymized and retired already (ADR-041).
     */
    Operative pseudonymize(String faction, UUID id, OperativeCaller caller);

    /**
     * Adds a manual entry to the history of an operative (ADR-053). The history decides which types the caller adds. A
     * frozen (pseudonymized and retired) operative accepts manual entries of ADMIN, JUDGE, and ORGA only (ADR-041).
     *
     * @param operative the operative; its stored state decides.
     * @param type      the type of the entry.
     * @param data      the text of the entry.
     * @param caller    the caller.
     * @return the stored entry.
     * @throws OperativeNotFoundException      if the operative does not exist.
     * @throws OperativePseudonymizedException if the operative is frozen and the caller is neither ADMIN, JUDGE, nor
     *                                         ORGA.
     * @throws OperativeAccessDeniedException  if the caller may not add an entry of the type.
     * @throws InvalidOperativeException       if type or text are missing or the text is too long.
     */
    HistoryEntry addHistory(Operative operative, HistoryType type, String data, OperativeCaller caller);
}
