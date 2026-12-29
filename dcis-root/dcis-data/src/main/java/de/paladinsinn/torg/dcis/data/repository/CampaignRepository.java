/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Campaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Repository of the campaign (ADR-062). */
public interface CampaignRepository extends JpaRepository<Campaign, UUID> {
    /**
     * @param slug the slug.
     * @return the campaign, also a deleted one.
     */
    Optional<Campaign> findBySlug(String slug);
}
