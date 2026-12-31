/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.api.dto.CampaignDto;
import de.paladinsinn.torg.dcis.api.dto.CampaignWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.CampaignApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.CampaignCommand;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.CampaignRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The campaign tools call the ports of the REST API with the caller of the request.
 */
class CampaignMcpToolsTest {
    private static final OperativeCaller ADMIN = new OperativeCaller("admin", Set.of("ADMIN"), UUID.randomUUID());

    private final CampaignQuery query = mock(CampaignQuery.class);
    private final CampaignCommand command = mock(CampaignCommand.class);
    private final CampaignRepeatCommand repeats = mock(CampaignRepeatCommand.class);
    private final CampaignApiMapper mapper = mock(CampaignApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final CampaignMcpTools tools = new CampaignMcpTools(query, command, repeats, mapper, support);

    @Test
    void theCampaignIsShownChangedAndRepeated() {
        Campaign campaign = Campaign.builder().name("SYN").build();
        CampaignDto dto = mock(CampaignDto.class);
        CampaignWriteDto body = new CampaignWriteDto("SYN", null, null, null, null, "SYN entry");
        when(support.caller()).thenReturn(ADMIN);
        when(query.current()).thenReturn(Optional.of(campaign));
        when(mapper.toDto(campaign)).thenReturn(dto);
        when(mapper.toCampaign(body)).thenReturn(campaign);
        when(command.update(campaign, "SYN entry", ADMIN)).thenReturn(campaign);
        when(repeats.repeatAll(ADMIN)).thenReturn(3);

        assertThat(tools.campaignCurrent()).isSameAs(dto);
        assertThat(tools.campaignUpdate(body)).isSameAs(dto);
        assertThat(tools.campaignRepeatEvents()).isEqualTo(3);
    }

    @Test
    void aMissingCampaignIsNotFound() {
        when(query.current()).thenReturn(Optional.empty());

        assertThatThrownBy(tools::campaignCurrent).isInstanceOf(CampaignNotFoundException.class);
    }
}
