/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.repository;

import de.paladinsinn.torg.cen.data.model.CampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

/**
 * Repository of the copy of the campaign (ADR-065).
 */
public interface CenCampaignRepository extends JpaRepository<CampaignEntity, String> {
    /**
     * Stores a campaign if there is none yet or if its version is higher than the stored one.
     *
     * @param slug    the slug.
     * @param version the version in the DCIS.
     * @param ced     the current Core Earth Date.
     * @return the number of the stored rows.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "INSERT INTO cen_campaign AS c (slug, version, ced) VALUES (:slug, :version, :ced)"
            + " ON CONFLICT (slug) DO UPDATE SET version = excluded.version, ced = excluded.ced"
            + " WHERE c.version < excluded.version")
    int advance(@Param("slug") String slug, @Param("version") int version, @Param("ced") LocalDate ced);
}
