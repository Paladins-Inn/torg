/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.Set;
import java.util.UUID;

/**
 * Driving port: changing user profiles (ADR-064). Every change writes a history event in the transaction of the change.
 * The login creates the profiles ({@link UserProfileLogin}).
 */
public interface UserProfileCommand {
    /**
     * Changes name, visibility, time zone, and the attributes that the caller may edit.
     *
     * @param id      the id of the profile.
     * @param changes the new data.
     * @param caller  the owner or an admin.
     * @return the changed profile.
     * @throws ProfileNotFoundException   if the profile does not exist or the caller may not see it.
     * @throws ConcurrentChangeException  if the profile changed since the user opened it.
     * @throws InvalidProfileException    if the data violates the rules.
     */
    UserProfile update(UUID id, UserProfileChanges changes, SecurityCaller caller);

    /**
     * Locks the profile (soft lock): it signs in without roles, and its API keys stop working.
     *
     * @param id     the id of the profile.
     * @param caller an admin; never for the own profile.
     * @return the locked profile.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if the caller is no admin or locks the own profile.
     */
    UserProfile lock(UUID id, SecurityCaller caller);

    /**
     * @param id     the id of the profile.
     * @param caller an admin.
     * @return the unlocked profile.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if the caller is no admin.
     */
    UserProfile unlock(UUID id, SecurityCaller caller);

    /**
     * Opens a closed account again before it is purged.
     *
     * @param id     the id of the profile.
     * @param caller an admin.
     * @return the restored profile.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if the caller is no admin.
     */
    UserProfile restore(UUID id, SecurityCaller caller);

    /**
     * Changes the roles at the identity provider first and in the profile afterwards (ADR-056). If the identity
     * provider fails, nothing changes; if the profile cannot be stored, the roles at the identity provider are set
     * back. Every granted and every revoked role needs the permission of the role policy; nobody removes a protected
     * role from the own profile.
     *
     * @param id      the id of the profile.
     * @param roles   the new roles; an empty set removes every role.
     * @param version the version the user opened; {@code null} skips the check.
     * @param caller  a caller whose roles may change the roles.
     * @return the changed profile.
     * @throws ProfileNotFoundException              if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException          if the caller may not change one of the changed roles.
     * @throws ConcurrentChangeException             if the profile changed since the user opened it.
     * @throws InvalidProfileException               if a role is not in the catalogue or a protected own role is
     *                                               removed.
     * @throws IdentityProviderUnavailableException if the identity provider could not change the roles.
     */
    UserProfile changeRoles(UUID id, Set<String> roles, Long version, SecurityCaller caller);

    /**
     * Grants one role with the write path of {@link #changeRoles}.
     *
     * @param id     the id of the profile.
     * @param role   the role to grant.
     * @param caller a caller whose roles may change the role.
     * @return the changed profile.
     */
    UserProfile grantRole(UUID id, String role, SecurityCaller caller);

    /**
     * Revokes one role with the write path of {@link #changeRoles}.
     *
     * @param id     the id of the profile.
     * @param role   the role to revoke.
     * @param caller a caller whose roles may change the role.
     * @return the changed profile.
     */
    UserProfile revokeRole(UUID id, String role, SecurityCaller caller);

    /**
     * Reads the roles of the user from the identity provider and stores them in the profile.
     *
     * @param id     the id of the profile.
     * @param caller an admin.
     * @return the profile with the roles of the identity provider.
     * @throws ProfileNotFoundException              if the profile does not exist.
     * @throws ProfileAccessDeniedException          if the caller is no admin.
     * @throws IdentityProviderUnavailableException if the identity provider could not read the roles.
     */
    UserProfile reloadRoles(UUID id, SecurityCaller caller);

    /**
     * Stores the DriveThruRPG API key of the owner; the persistence encrypts it (ADR-009).
     *
     * @param id     the id of the own profile.
     * @param key    the key in plain text.
     * @param caller the owner.
     * @return the changed profile.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if the caller does not own the profile.
     * @throws InvalidProfileException      if the key is blank or too long.
     */
    UserProfile setDriveThruRpgApiKey(UUID id, String key, SecurityCaller caller);

    /**
     * @param id     the id of the own profile.
     * @param caller the owner.
     * @return the profile without DriveThruRPG API key.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if the caller does not own the profile.
     */
    UserProfile removeDriveThruRpgApiKey(UUID id, SecurityCaller caller);
}
