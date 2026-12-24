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
     * answer never reveals a profile the caller may not see. A new entry that names the preceding judge of an active
     * arbitration of the profile leaves the judge in place and adds a history entry to the arbitration (ADR-060): the
     * blacklists count at the assignment and at a change of the parties only.
     *
     * @param id           the id of the profile.
     * @param changes      the new data and the version the user opened.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the owner, a judge, or an admin.
     * @return the changed profile.
     * @throws UserProfileNotFoundException   if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees but does not manage the profile.
     * @throws ConcurrentChangeException      if the profile changed since the user opened it.
     * @throws InvalidUserProfileException    if the data or the text violates the rules.
     */
    UserProfile update(UUID id, UserProfileChanges changes, String historyEntry, OperativeCaller caller);

    /**
     * Deactivates the profile; nothing happens if it does not exist, the caller may not see it, or it is deactivated
     * already.
     *
     * @param id     the id of the profile.
     * @param caller the owner, a judge, or an admin.
     * @throws OperativeAccessDeniedException if the caller sees but does not manage the profile.
     */
    void delete(UUID id, OperativeCaller caller);

    /**
     * Activates a deactivated profile again; its data, roles, and blacklist stay.
     *
     * @param id     the id of the profile.
     * @param caller the owner, a judge, or an admin.
     * @return the active profile.
     * @throws UserProfileNotFoundException   if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees but does not manage the profile.
     */
    UserProfile restore(UUID id, OperativeCaller caller);

    /**
     * Changes the roles at the identity provider first and then in the profile (ADR-056). If the identity provider
     * fails, nothing changes; if the profile cannot be stored, the roles at the identity provider are set back. Every
     * role that the change grants or removes needs the permission of {@link UserProfileRolePolicy}: an admin sets every
     * role, an orga appoints and removes judges of other profiles, and the owner sets {@code HANDLER} and
     * {@code COMMANDER} and removes {@code JUDGE} and {@code ORGA} of the own profile.
     *
     * @param id           the id of the profile.
     * @param roles        the new roles; an empty set removes every role.
     * @param version      the version the user opened; {@code null} skips the check for a concurrent change.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       an admin, an orga, or the owner.
     * @return the changed profile.
     * @throws UserProfileNotFoundException          if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException        if the caller may not grant or remove one of the changed roles.
     * @throws ConcurrentChangeException             if the profile changed since the user opened it.
     * @throws InvalidUserProfileException           if the roles are missing, an admin removes the role
     *                                               {@code ADMIN} from their own profile, or the text is too long.
     * @throws IdentityProviderUnavailableException if the identity provider could not change the roles.
     */
    UserProfile changeRoles(UUID id, Set<UserRole> roles, Integer version, String historyEntry, OperativeCaller caller);

    /**
     * The self-service of the roles: the owner decides the roles {@code HANDLER} and {@code COMMANDER} of the own
     * profile (ADR-056). The other roles of the profile stay. The change takes the write path of
     * {@link #changeRoles}: identity provider first, compensation, optimistic lock, and the history entry with the
     * default text.
     *
     * @param id                  the id of the own profile.
     * @param handlerAndCommander the wanted self-service roles; {@code null} or empty removes both.
     * @param version             the version the user opened; {@code null} skips the check for a concurrent change.
     * @param caller              the owner of the profile.
     * @return the changed profile.
     * @throws UserProfileNotFoundException          if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException        if the caller does not own the profile, or the set names a role
     *                                               that the owner may not grant, such as {@code JUDGE}.
     * @throws ConcurrentChangeException             if the profile changed since the user opened it.
     * @throws IdentityProviderUnavailableException if the identity provider could not change the roles.
     */
    UserProfile changeOwnRoles(UUID id, Set<UserRole> handlerAndCommander, Integer version, OperativeCaller caller);

    /**
     * The holder resigns the role {@code JUDGE} or {@code ORGA} of the own profile (ADR-056), with the write path of
     * {@link #changeRoles}. The history entry reads {@code Resigned the role <role>}.
     *
     * @param id      the id of the own profile.
     * @param role    the role to resign.
     * @param version the version the user opened; {@code null} skips the check for a concurrent change.
     * @param caller  the owner of the profile.
     * @return the changed profile.
     * @throws UserProfileNotFoundException          if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException        if the caller does not own the profile.
     * @throws ConcurrentChangeException             if the profile changed since the user opened it.
     * @throws InvalidUserProfileException           if the role is neither {@code JUDGE} nor {@code ORGA}
     *                                               ({@code violation.resign-role}) or the profile does not hold it
     *                                               ({@code violation.role-not-held}).
     * @throws IdentityProviderUnavailableException if the identity provider could not change the roles.
     */
    UserProfile resign(UUID id, UserRole role, Integer version, OperativeCaller caller);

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
