/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port: persistence of the user profiles (ADR-064), tables {@code torg_user_profile},
 * {@code torg_user_profile_role}, and {@code torg_user_profile_attribute}. The adapter encrypts email, Discord id,
 * DriveThruRPG API key, and the encrypted attributes (ADR-009).
 */
public interface UserProfilePersistencePort {
    /**
     * @param id the id of the profile.
     * @return the profile, if it exists.
     */
    Optional<UserProfile> findById(UUID id);

    /**
     * @param issuer  the OpenID Connect issuer.
     * @param subject the OpenID Connect subject.
     * @return the profile of the identity, if it exists.
     */
    Optional<UserProfile> findByIdentity(String issuer, String subject);

    /**
     * @param userName the user name, compared exactly.
     * @return the profile of the user name, if it exists.
     */
    Optional<UserProfile> findByUserName(String userName);

    /**
     * @param digests the candidate digests of a Discord id ({@code SecretDigest#candidates}).
     * @return the profile whose stored digest is one of them, if it exists.
     */
    Optional<UserProfile> findByDiscordIdDigest(Collection<String> digests);

    /**
     * Locks the profile of a caller and the profile that the caller changes until the end of the transaction, in the
     * order of their ids, and then reads the roles that the caller holds now. A concurrent change of either profile
     * waits, so two administrators who revoke each other run one after the other (ADR-064). The roles come from the
     * database, also if the transaction read the profile before.
     *
     * @param callerId  the id of the profile of the caller.
     * @param profileId the id of the profile to change; may be the profile of the caller or no stored profile.
     * @return the stored roles of the caller; empty if the profile of the caller is missing, locked, or closed.
     */
    Set<String> lockAndReadRoles(UUID callerId, UUID profileId);

    /**
     * @param filter  the filter.
     * @param request the requested page.
     * @return a page of the matching profiles, ordered by name (ignoring the case) and id.
     */
    Page<UserProfile> find(UserProfileFilter filter, PageRequest request);

    /**
     * Stores the profile, its roles, its attributes, and its history event in one transaction: all are stored, or
     * nothing. A new profile has the version {@code null}; a stored profile whose version changed meanwhile is
     * refused with an exception (optimistic locking). Unique keys: identity, user name, and Discord id digest.
     *
     * @param profile the profile to create or update.
     * @param event   the history event of the change.
     * @return the stored profile with its new version.
     */
    UserProfile save(UserProfile profile, ProfileHistoryEvent event);

    /**
     * Stores a change of a stored profile whose history event the caller writes itself in the same transaction, with
     * {@link ProfileHistoryPersistencePort#append} (ADR-053, ADR-064): for example the history recorder of an
     * application that stores the data of its own of the profile. The method joins the transaction of the caller, so
     * the change and its history event commit or fail together. The rules of {@link #save(UserProfile,
     * ProfileHistoryEvent)} apply: optimistic locking and unique keys. The use cases of {@code torg-security} always
     * store a change with its history event.
     *
     * @param profile the stored profile with the version the change read.
     * @return the stored profile with its new version.
     */
    UserProfile save(UserProfile profile);

    /**
     * Records the time of the last role check for an API key (ADR-061); changes neither the version nor the time of
     * the last change and writes no history event.
     *
     * @param id       the id of the profile.
     * @param verified the time of the check.
     */
    void recordRolesVerified(UUID id, Instant verified);

    /**
     * Deletes the closed profiles that are not on hold and whose purge time is not after the given time, with
     * everything that refers to them (cascade): roles, attributes, history, API keys, and link codes.
     *
     * @param now the current time.
     * @return the ids of the deleted profiles, so the use case publishes their deletion.
     */
    List<UUID> purge(Instant now);

    /**
     * @param now the current time.
     * @return the ids of the closed profiles that are not on hold and whose purge time is not after the given time.
     */
    List<UUID> findPurgeDue(Instant now);

    /**
     * Locks the profile until the end of the transaction of the caller if it is still due for the purge: closed, not on
     * hold, and with a purge time that is not after the given time. The lock keeps a restore or a retention hold from
     * taking the profile off the purge, and a second purge of the same profile waits and then finds it gone.
     *
     * @param id  the id of the profile.
     * @param now the current time.
     * @return {@code true} if the profile is due and locked.
     */
    boolean lockIfPurgeDue(UUID id, Instant now);

    /**
     * Deletes the profile with everything that refers to it (cascade): roles, attributes, history, API keys, and link
     * codes; joins the transaction of the caller.
     *
     * @param id the id of the profile.
     * @return {@code true} if the profile existed.
     */
    boolean delete(UUID id);
}
