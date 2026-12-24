/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the API keys of the user profiles (ADR-061).
 */
public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {
    /**
     * @param ownerProfileId the id of the user profile.
     * @return the keys of the profile, the newest first.
     */
    List<ApiKey> findByOwnerProfileIdOrderByCreatedDescIdAsc(UUID ownerProfileId);

    /**
     * @param prefix the prefix {@code dcis_<id>}.
     * @return the keys with the prefix.
     */
    List<ApiKey> findByPrefix(String prefix);

    /**
     * Records the last use of a key with one update statement; the version and the time of the last change stay, so
     * the use never conflicts with a change by the owner.
     *
     * @param id       the id of the key.
     * @param lastUsed the time of the use.
     * @return the number of changed rows: one, or zero for a revoked key.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ApiKey k set k.lastUsed = :lastUsed where k.id = :id")
    int recordUse(@Param("id") UUID id, @Param("lastUsed") OffsetDateTime lastUsed);
}
