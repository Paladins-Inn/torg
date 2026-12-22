/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Set;
import java.util.UUID;

/**
 * Driving port: changing user profiles (ADR-056). Every change writes a history entry in the transaction of the change
 * (ADR-053). There is no use case to create a profile: the login creates it ({@link UserProfileLogin}).
 */
public interface UserProfileCommand {
    /**
     * Changes name, visibility, and blacklist. The roles never change with it. The blacklist may name the profiles the
     * caller may see and the profiles that are on it already; any other id is rejected like an unknown one, so the
     * answer never reveals a profile the caller may not see.
     *
     * @param id           the id of the profile.
     * @param changes      the new data and the version the user opened.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the owner, a judge, or an admin.
     * @return the changed profile.
     * @throws UserProfileNotFoundException   if the profile does not exist.
     * @throws OperativeAccessDeniedException if the caller does not manage the profile.
     * @throws ConcurrentChangeException      if the profile changed since the user opened it.
     * @throws InvalidUserProfileException    if the data or the text violates the rules.
     */
    UserProfile update(UUID id, UserProfileChanges changes, String historyEntry, OperativeCaller caller);

    /**
     * Deactivates the profile; nothing happens if it does not exist or is deactivated already.
     *
     * @param id     the id of the profile.
     * @param caller the owner, a judge, or an admin.
     * @throws OperativeAccessDeniedException if the caller does not manage the profile.
     */
    void delete(UUID id, OperativeCaller caller);

    /**
     * Activates a deactivated profile again; its data, roles, and blacklist stay.
     *
     * @param id     the id of the profile.
     * @param caller the owner, a judge, or an admin.
     * @return the active profile.
     * @throws UserProfileNotFoundException   if the profile does not exist.
     * @throws OperativeAccessDeniedException if the caller does not manage the profile.
     */
    UserProfile restore(UUID id, OperativeCaller caller);

    /**
     * Changes the roles at the identity provider first and then in the profile (ADR-056). If the identity provider
     * fails, nothing changes; if the profile cannot be stored, the roles at the identity provider are set back.
     *
     * @param id           the id of the profile.
     * @param roles        the new roles; they MUST contain the base role.
     * @param version      the version the user opened; {@code null} skips the check for a concurrent change.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       an admin.
     * @return the changed profile.
     * @throws UserProfileNotFoundException          if the profile does not exist.
     * @throws OperativeAccessDeniedException        if the caller is no admin.
     * @throws ConcurrentChangeException             if the profile changed since the user opened it.
     * @throws InvalidUserProfileException           if the roles lack the base role, an admin removes the role
     *                                               {@code ADMIN} from their own profile, or the text is too long.
     * @throws IdentityProviderUnavailableException if the identity provider could not change the roles.
     */
    UserProfile changeRoles(UUID id, Set<UserRole> roles, Integer version, String historyEntry, OperativeCaller caller);

    /**
     * Changes the factions for which a commander wants to run missions and notes to operatives (ADR-056). The roles
     * stay, and the identity provider is not called. The change writes a history entry.
     *
     * @param id           the id of the profile.
     * @param factionSlugs the slugs of the factions; every slug names a known faction.
     * @param version      the version the caller read; {@code null} skips the check.
     * @param caller       the owner of the profile or an admin.
     * @return the changed profile.
     * @throws UserProfileNotFoundException   if the profile does not exist.
     * @throws OperativeAccessDeniedException if the caller is neither the owner nor an admin.
     * @throws ConcurrentChangeException      if the profile changed since the caller read it.
     * @throws InvalidUserProfileException    if the profile has not the role {@code COMMANDER}.
     * @throws UnknownFactionException        if a slug names no known faction.
     */
    UserProfile updateCommanderFactions(UUID id, Set<String> factionSlugs, Integer version, OperativeCaller caller);

    /**
     * Reads the roles of the user from the identity provider and stores them in the profile.
     *
     * @param id     the id of the profile.
     * @param caller a judge or an admin.
     * @return the profile with the roles of the identity provider.
     * @throws UserProfileNotFoundException          if the profile does not exist.
     * @throws OperativeAccessDeniedException        if the caller is neither judge nor admin.
     * @throws IdentityProviderUnavailableException if the identity provider could not read the roles.
     */
    UserProfile reloadRoles(UUID id, OperativeCaller caller);
}
