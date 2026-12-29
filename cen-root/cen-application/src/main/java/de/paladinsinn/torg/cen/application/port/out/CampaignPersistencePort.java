/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.Campaign;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Driven port of the copy of the campaign (ADR-065).
 */
public interface CampaignPersistencePort {
    /**
     * @return the stored campaign; empty until its first event arrives.
     */
    Optional<Campaign> find();

    /**
     * Stores a campaign if its version is higher than the stored one. The check and the change are one step, so of two
     * parallel events the newer one stays.
     *
     * @param campaign the state of the campaign.
     * @return {@code true} if the campaign was stored.
     */
    boolean advance(Campaign campaign);

    /**
     * @return the current Core Earth Date of the campaign; its start until the first event arrives.
     */
    default LocalDate currentCed() {
        return find().map(Campaign::ced).orElse(Campaign.START);
    }
}
