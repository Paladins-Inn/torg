/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the one-time link codes (ADR-064).
 */
public interface TorgLinkCodeRepository extends JpaRepository<TorgLinkCodeEntity, String> {
    /**
     * @param digests the candidate digests; not empty.
     * @param purpose the purpose.
     * @return the code whose digest is one of them.
     */
    Optional<TorgLinkCodeEntity> findFirstByCodeDigestInAndPurpose(Collection<String> digests, String purpose);

    /**
     * @param profileId the id of the profile.
     * @param purpose   the purpose.
     * @return the number of deleted codes.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TorgLinkCodeEntity c where c.profileId = :profileId and c.purpose = :purpose")
    int deleteByProfile(@Param("profileId") UUID profileId, @Param("purpose") String purpose);

    /**
     * @param now the current time.
     * @return the number of deleted codes that expired at or before the time.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TorgLinkCodeEntity c where c.expires <= :now")
    int deleteExpired(@Param("now") Instant now);

    /**
     * @param codeDigest the digest of the code.
     * @return the number of deleted codes: one, or zero if it is gone.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TorgLinkCodeEntity c where c.codeDigest = :codeDigest")
    int deleteByDigest(@Param("codeDigest") String codeDigest);
}
