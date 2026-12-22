/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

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
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     * @throws InvalidOperativeException      if the operative violates the naming rules.
     */
    Operative save(Operative operative, OperativeCaller caller);

    /**
     * Retires the stored state of an operative and persists the retirement.
     *
     * @param operative the operative to retire.
     * @param caller    the caller retiring the operative; must own it or be privileged.
     * @return the retired operative.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     */
    Operative retire(Operative operative, OperativeCaller caller);

    /**
     * Deletes an operative by pseudonymizing it (its registrations are kept); does nothing if it does not exist.
     *
     * @param operative the operative to delete.
     * @param caller    the caller deleting the operative; must own it or be privileged.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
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
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeNotFoundException     if the operative belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     * @throws InvalidOperativeException      if the operative violates the rules.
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
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeNotFoundException     if the operative belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     * @throws InvalidOperativeException      if the operative violates the rules or the text is too long.
     */
    Operative save(String faction, Operative operative, String historyEntry, OperativeCaller caller);

    /**
     * Retires an operative of a faction.
     *
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @param caller  the caller; must own the operative or be privileged.
     * @return the retired operative.
     * @throws OperativeNotFoundException     if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     */
    Operative retire(String faction, UUID id, OperativeCaller caller);

    /**
     * Pseudonymizes (and retires) an operative of a faction and deletes its uploaded portrait.
     *
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @param caller  the caller; must own the operative or be privileged.
     * @return the pseudonymized operative.
     * @throws OperativeNotFoundException     if the operative does not exist in the faction.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     */
    Operative pseudonymize(String faction, UUID id, OperativeCaller caller);
}
