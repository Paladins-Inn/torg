/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the user profiles (ADR-056).
 */
public interface UserProfileRepository extends JpaRepository<UserProfile, UUID>,
        JpaSpecificationExecutor<UserProfile> {
    /**
     * @param issuer  the OpenID Connect issuer.
     * @param subject the OpenID Connect subject.
     * @return the profile of the identity, deactivated ones included.
     */
    Optional<UserProfile> findByIssuerAndSubject(String issuer, String subject);

    /**
     * @param userName the user name.
     * @return the profile of the user name, deactivated ones included.
     */
    Optional<UserProfile> findByUserName(String userName);

    /**
     * Records the last check of the roles at the identity provider for an API key (ADR-061) with one update
     * statement; the version and the time of the last change stay.
     *
     * @param id       the id of the profile.
     * @param verified the time of the check.
     * @return the number of changed rows.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserProfile p set p.rolesVerified = :verified where p.id = :id")
    int recordRolesVerified(@Param("id") UUID id, @Param("verified") OffsetDateTime verified);
}
