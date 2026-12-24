/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the user profiles (ADR-056).
 */
public interface UserProfilePersistencePort {
    /**
     * @param id the id of the profile.
     * @return the profile, deactivated ones included, if it exists.
     */
    Optional<UserProfile> findById(UUID id);

    /**
     * @param issuer  the OpenID Connect issuer.
     * @param subject the OpenID Connect subject.
     * @return the profile of the identity, deactivated ones included, if it exists.
     */
    Optional<UserProfile> findByIdentity(String issuer, String subject);

    /**
     * @param userName the user name ({@code preferred_username}).
     * @return the profile of the user name, deactivated ones included, if it exists.
     */
    Optional<UserProfile> findByUserName(String userName);

    /**
     * @param ids the ids of profiles.
     * @return the existing profiles among the ids, deactivated ones included, ordered by name.
     */
    List<UserProfile> findAllById(Collection<UUID> ids);

    /**
     * @param search  the search.
     * @param request the requested page.
     * @return a page of the matching profiles, ordered by name.
     */
    Page<UserProfile> find(UserProfileSearch search, PageRequest request);

    /**
     * @param search the search.
     * @return all matching profiles, ordered by name.
     */
    List<UserProfile> findAll(UserProfileSearch search);

    /**
     * Stores the profile and its history entry in one transaction: both are stored, or neither (ADR-053).
     *
     * @param profile the profile to create or update.
     * @param entry   the history entry of the change.
     * @return the persisted profile.
     */
    UserProfile save(UserProfile profile, HistoryEntry entry);

    /**
     * Records the time of the last check of the roles and the account at the identity provider for an API key
     * (ADR-061); changes neither the version nor the time of the last change of the profile, and writes no history
     * entry.
     *
     * @param id       the id of the profile.
     * @param verified the time of the check.
     */
    void recordRolesVerified(UUID id, OffsetDateTime verified);
}
