/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.Campaign;

import java.util.Optional;

/** Driven port: stores the campaign (ADR-062). */
public interface CampaignPersistencePort {
    /**
     * @param slug the slug of the campaign.
     * @return the campaign, also a deleted one.
     */
    Optional<Campaign> findBySlug(String slug);

    /**
     * @param campaign the changed campaign; a campaign that does not exist is created.
     * @return the stored campaign.
     * @throws de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException if the stored version differs.
     */
    Campaign save(Campaign campaign);
}
