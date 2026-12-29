/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.CampaignEventCommand;
import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.domain.Campaign;
import lombok.extern.slf4j.Slf4j;

import java.util.Objects;

/**
 * Keeps the copy of the campaign up to date with the DCIS events (ADR-065).
 */
@Slf4j
public class CampaignEventService implements CampaignEventCommand {
    private final CampaignPersistencePort campaigns;

    /**
     * @param campaigns the copy of the campaign.
     */
    public CampaignEventService(final CampaignPersistencePort campaigns) {
        this.campaigns = Objects.requireNonNull(campaigns, "campaigns");
    }

    @Override
    public boolean update(final Campaign campaign) {
        if (!Campaign.ONLY_SLUG.equals(campaign.slug())) {
            log.warn("Event of an unknown campaign ignored. version={}", campaign.version());
            return false;
        }
        boolean stored = campaigns.advance(campaign);
        log.info("Campaign event received. version={} ced={} stored={}", campaign.version(), campaign.ced(), stored);
        return stored;
    }
}
