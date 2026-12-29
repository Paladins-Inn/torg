/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.CampaignWriteDto;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Missing and present values in the REST representation of the campaign (ADR-062). */
class CampaignApiMapperTest {
    private final CampaignApiMapper mapper = new CampaignApiMapperImpl();

    @Test
    void missingValuesStayMissing() {
        assertThat(mapper.toDto(Campaign.builder().slug("syn").build())).satisfies(dto -> {
            assertThat(dto.created()).isNull();
            assertThat(dto.heroFactions()).isEmpty();
        });
        assertThat(mapper.toCampaign(new CampaignWriteDto("SYN", null, null, null, null, null))).satisfies(campaign -> {
            assertThat(campaign.getShortDescription()).isNull();
            assertThat(campaign.getHeroFactions()).isEmpty();
            assertThat(campaign.getVillainFactions()).isEmpty();
        });
    }

    @Test
    void presentValuesAreTakenOver() {
        assertThat(mapper.toCampaign(new CampaignWriteDto("SYN", "SYN text", Campaign.START, List.of("syn-b", "syn-a"),
                List.of("syn-c"), null))).satisfies(campaign -> {
            assertThat(campaign.getShortDescription()).isEqualTo("SYN text");
            assertThat(campaign.getVersion()).as("never from a client").isNull();
            assertThat(mapper.toDto(campaign).heroFactions()).containsExactly("syn-a", "syn-b");
        });
    }
}
