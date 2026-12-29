/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.domain.Campaign;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The copy of the campaign (ADR-065): stale, repeated, and foreign events change nothing.
 */
class CampaignEventServiceTest {
    private static final LocalDate MARCH = LocalDate.of(2018, 3, 31);

    private final InMemoryStores.Campaigns campaigns = new InMemoryStores.Campaigns();
    private final CampaignEventService service = new CampaignEventService(campaigns);

    @Test
    void onlyANewerVersionMovesTheCurrentDay() {
        assertThat(campaigns.currentCed()).isEqualTo("2017-04-02");

        assertThat(service.update(new Campaign(Campaign.ONLY_SLUG, 3, MARCH))).isTrue();
        assertThat(service.update(new Campaign(Campaign.ONLY_SLUG, 3, MARCH))).isFalse();
        assertThat(service.update(new Campaign(Campaign.ONLY_SLUG, 2, MARCH.minusDays(1)))).isFalse();

        assertThat(campaigns.currentCed()).isEqualTo(MARCH);
    }

    @Test
    void anotherCampaignIsIgnored() {
        assertThat(service.update(new Campaign("syn-other", 9, MARCH))).isFalse();

        assertThat(campaigns.find()).isEmpty();
    }
}
