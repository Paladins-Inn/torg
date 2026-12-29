/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.Set;
import java.util.UUID;

/**
 * Driving port: changing the data that only the DCIS keeps for a user profile (ADR-056, ADR-064), the blacklist and the
 * commander factions. Every change writes an entry into the history of the shared profile after the commit of the
 * change (ADR-053). The shared profiles of {@code torg-security} own every other change: the name, the visibility, the
 * time zone, the roles, the lifecycle, the API keys, and the Discord link.
 */
public interface UserProfileCommand {
    /**
     * Changes the blacklist. The blacklist may name the profiles the caller may see and the profiles that are on it
     * already; any other id is rejected like an unknown one, so the answer never reveals a profile the caller may not
     * see. A new entry that names the preceding judge of an active arbitration of the profile leaves the judge in place
     * and adds a history entry to the arbitration (ADR-060): the blacklists count at the assignment and at a change of
     * the parties only.
     *
     * @param id           the id of the profile.
     * @param blacklist    the ids of the blocked profiles; {@code null} for none.
     * @param shown        the blacklist that the form showed, so an entry that somebody else removed does not come back;
     *                     {@code null} if the new blacklist replaces the stored one.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the owner, a judge, or an admin.
     * @return the changed profile.
     * @throws UserProfileNotFoundException   if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees but does not manage the profile.
     * @throws ConcurrentChangeException      if somebody else changes the profile at the same moment.
     * @throws InvalidUserProfileException    if the blacklist or the text violates the rules.
     */
    UserProfile updateBlacklist(UUID id, Set<UUID> blacklist, Set<UUID> shown, String historyEntry,
                                OperativeCaller caller);

    /**
     * Changes the factions for which a commander wants to run missions and notes to operatives (ADR-056). The roles
     * stay, and the identity provider is not called. The change writes a history entry.
     *
     * @param id           the id of the profile.
     * @param factionSlugs the slugs of the factions; every slug names a known faction.
     * @param shown        the factions that the form showed, so a faction that somebody else removed does not come
     *                     back; {@code null} if the new factions replace the stored ones.
     * @param caller       the owner of the profile or an admin.
     * @return the changed profile.
     * @throws UserProfileNotFoundException   if the profile does not exist.
     * @throws OperativeAccessDeniedException if the caller is neither the owner nor an admin.
     * @throws ConcurrentChangeException      if somebody else changes the profile at the same moment.
     * @throws InvalidUserProfileException    if the profile has not the role {@code COMMANDER}.
     * @throws UnknownFactionException        if a slug names no known faction.
     */
    UserProfile updateCommanderFactions(UUID id, Set<String> factionSlugs, Set<String> shown, OperativeCaller caller);
}
