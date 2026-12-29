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
import java.util.List;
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
     * Locks the profiles in the order of their ids until the end of the transaction, so transactions that lock the same
     * profiles never wait for each other in a circle. The lock is the one of an update of the row: rows that refer to
     * the profile, such as history entries, can still be written.
     *
     * @param ids the ids of the profiles; not empty.
     * @return the ids of the stored profiles, all locked.
     */
    @Query(value = "SELECT id FROM torg_user_profile WHERE id IN (:ids) ORDER BY id FOR NO KEY UPDATE",
            nativeQuery = true)
    List<UUID> lockByIds(@Param("ids") Collection<UUID> ids);

    /**
     * Reads the roles from the database and not from a profile that the transaction already holds.
     *
     * @param id the id of the profile.
     * @return the roles of the profile; empty if it is missing, locked, or closed.
     */
    @Query("select r from TorgUserProfileEntity p join p.roles r"
            + " where p.id = :id and p.locked is null and p.closedAt is null")
    List<String> findRolesOfActive(@Param("id") UUID id);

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
     * Finds and locks the closed profiles that are not on hold and whose purge time has come; the lock holds until the
     * end of the transaction, so no change takes a found profile off the purge.
     *
     * @param now the current time.
     * @return the ids of the profiles to purge.
     */
    @Query(value = "SELECT id FROM torg_user_profile WHERE closed_at IS NOT NULL AND retention_hold = false"
            + " AND purge_after IS NOT NULL AND purge_after <= :now FOR UPDATE", nativeQuery = true)
    List<UUID> lockPurgeDue(@Param("now") Instant now);

    /**
     * @param now the current time.
     * @return the ids of the closed profiles that are not on hold and whose purge time has come, without a lock.
     */
    @Query(value = "SELECT id FROM torg_user_profile WHERE closed_at IS NOT NULL AND retention_hold = false"
            + " AND purge_after IS NOT NULL AND purge_after <= :now ORDER BY purge_after, id", nativeQuery = true)
    List<UUID> findPurgeDue(@Param("now") Instant now);

    /**
     * Locks the profile if it is still due for the purge; the lock holds until the end of the transaction. A concurrent
     * purge of the same profile waits for the lock and then finds no row.
     *
     * @param id  the id of the profile.
     * @param now the current time.
     * @return the id if the profile is due and locked.
     */
    @Query(value = "SELECT id FROM torg_user_profile WHERE id = :id AND closed_at IS NOT NULL"
            + " AND retention_hold = false AND purge_after IS NOT NULL AND purge_after <= :now FOR UPDATE",
            nativeQuery = true)
    Optional<UUID> lockIfPurgeDue(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * Deletes the profiles; the database deletes the rows that refer to them ({@code ON DELETE CASCADE}).
     *
     * @param ids the ids of the profiles; not empty.
     * @return the number of deleted profiles.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM torg_user_profile WHERE id IN (:ids)", nativeQuery = true)
    int deleteByIds(@Param("ids") Collection<UUID> ids);

    /**
     * Deletes the former values of the profiles from the change log (ADR-066).
     *
     * @param ids the ids of the profiles; not empty.
     * @return the number of deleted rows.
     */
    @Modifying
    @Query(value = "DELETE FROM torg_user_profile_aud WHERE id IN (:ids)", nativeQuery = true)
    int deleteAuditRows(@Param("ids") Collection<UUID> ids);

    /**
     * Deletes the former roles of the profiles from the change log (ADR-066).
     *
     * @param ids the ids of the profiles; not empty.
     * @return the number of deleted rows.
     */
    @Modifying
    @Query(value = "DELETE FROM torg_user_profile_role_aud WHERE user_profile_id IN (:ids)", nativeQuery = true)
    int deleteRoleAuditRows(@Param("ids") Collection<UUID> ids);
}
