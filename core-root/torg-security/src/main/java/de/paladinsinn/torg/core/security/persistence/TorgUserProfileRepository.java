/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the user profiles (ADR-064).
 */
public interface TorgUserProfileRepository extends JpaRepository<TorgUserProfileEntity, UUID>,
        JpaSpecificationExecutor<TorgUserProfileEntity> {
    /**
     * @param issuer  the OpenID Connect issuer.
     * @param subject the OpenID Connect subject.
     * @return the profile of the identity.
     */
    Optional<TorgUserProfileEntity> findByIssuerAndSubject(String issuer, String subject);

    /**
     * @param userName the user name, compared exactly.
     * @return the profile of the user name.
     */
    Optional<TorgUserProfileEntity> findByUserName(String userName);

    /**
     * @param digests the candidate digests of a Discord id; not empty.
     * @return the profile whose digest is one of them; the digest is unique, so at most one matches per key.
     */
    Optional<TorgUserProfileEntity> findFirstByDiscordIdDigestIn(Collection<String> digests);

    /**
     * Records the last role check with one update statement; the version and the time of the last change stay.
     *
     * @param id       the id of the profile.
     * @param verified the time of the check.
     * @return the number of changed rows.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update TorgUserProfileEntity p set p.rolesVerified = :verified where p.id = :id")
    int recordRolesVerified(@Param("id") UUID id, @Param("verified") Instant verified);

    /**
     * Deletes the closed profiles that are not on hold and whose purge time has come; the database deletes the rows
     * that refer to them ({@code ON DELETE CASCADE}).
     *
     * @param now the current time.
     * @return the number of deleted profiles.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM torg_user_profile WHERE closed_at IS NOT NULL AND retention_hold = false"
            + " AND purge_after IS NOT NULL AND purge_after <= :now", nativeQuery = true)
    int purge(@Param("now") Instant now);
}
