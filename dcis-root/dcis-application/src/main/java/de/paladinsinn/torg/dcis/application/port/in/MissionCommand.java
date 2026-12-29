/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Mission;

import java.util.Set;
import java.util.UUID;

/**
 * Driving port: changing missions. Only {@code ORGA} and {@code ADMIN} create missions; a mission has at least one
 * faction. {@code ORGA}, {@code JUDGE}, and {@code ADMIN} change, restore, and assign missions to factions; only
 * {@code ORGA} and {@code ADMIN} delete them ({@link MissionVisibility}). Every change writes its history entry in the
 * transaction of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface MissionCommand {
    /**
     * Creates a mission from a draft; id, version, and timestamps are new.
     *
     * @param mission      the draft of the mission.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created mission}.
     * @param caller       the caller.
     * @return the created mission.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws InvalidMissionException        if the mission violates the rules, has no faction, or names an unknown
     *                                        faction.
     */
    Mission create(Mission mission, String historyEntry, OperativeCaller caller);

    /**
     * Changes the details of a mission. The factions of the changes replace the stored factions; the mission keeps at
     * least one faction.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the mission.
     * @param changes          the changed mission; the last save wins.
     * @param shown            what the form showed; {@code null} if the caller sends the complete new state.
     * @param historyEntry     the text of the history entry; {@code null} or blank for {@code Modified mission}.
     * @param caller           the caller.
     * @return the changed mission.
     * @throws MissionNotFoundException       if the mission does not exist, is deleted, or is not assigned to the named
     *                                        faction.
     * @throws OperativeAccessDeniedException if the caller may not change the mission or its factions.
     * @throws ConcurrentChangeException      if the mission was published or withdrawn since the user opened
     *                                        the form, or if somebody else saves it at the same moment.
     * @throws InvalidMissionException        if the mission violates the rules or names an unknown faction.
     */
    Mission update(String requestedFaction, UUID id, Mission changes, MissionShown shown, String historyEntry, OperativeCaller caller);

    /**
     * Assigns a mission to further factions; the factions it is assigned to already stay (faction-assign-mission).
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the mission.
     * @param factions         the slugs of the factions to add.
     * @param caller           the caller; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return the changed mission.
     * @throws MissionNotFoundException       if the mission does not exist, is deleted, or is not assigned to the named
     *                                        faction.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA}, {@code JUDGE}, nor {@code ADMIN}.
     * @throws InvalidMissionException        if one of the factions is not known; then none is assigned.
     */
    Mission assignFactions(String requestedFaction, UUID id, Set<String> factions, OperativeCaller caller);

    /**
     * Deletes a mission (soft delete): sets its deletion timestamp and writes the history entry. Its briefings,
     * debriefs, and history stay, and it can be restored. Does nothing if the mission does not exist, is not assigned
     * to the named faction, or is deleted already.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the mission.
     * @param caller           the caller; {@code ORGA} or {@code ADMIN}.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     */
    void delete(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Restores a deleted mission; an active mission stays unchanged.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the mission.
     * @param caller           the caller.
     * @return the restored mission.
     * @throws MissionNotFoundException       if the mission does not exist or is not assigned to the named faction.
     * @throws OperativeAccessDeniedException if the caller does not manage missions.
     */
    Mission restore(String requestedFaction, UUID id, OperativeCaller caller);
}
