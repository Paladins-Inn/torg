/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.CampaignDto;
import de.paladinsinn.torg.dcis.api.dto.CampaignWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.CampaignApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.CampaignCommand;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.CampaignRepeatCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * The MCP tools of the campaign with its current Core Earth Date (ADR-062, ADR-070), like the REST API at
 * {@code /api/campaign}: everyone reads, {@code ORGA} and {@code ADMIN} change it, and {@code ADMIN} sends the events
 * of the campaign objects again.
 */
@Component
@RequiredArgsConstructor
public class CampaignMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.campaign.enabled}. */
    public static final String GROUP = "campaign";

    private final CampaignQuery query;
    private final CampaignCommand command;
    private final CampaignRepeatCommand repeats;
    private final CampaignApiMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @return the campaign with its current Core Earth Date.
     */
    @McpTool(name = "campaign_current", description = "Shows the campaign with its current Core Earth Date (CED) and "
            + "its hero and villain factions.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public CampaignDto campaignCurrent() {
        return mapper.toDto(query.current().orElseThrow(CampaignNotFoundException::new));
    }

    /**
     * @param campaign the new fields of the campaign.
     * @return the changed campaign.
     */
    @McpTool(name = "campaign_update", description = "Changes the campaign, for example its current Core Earth Date.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public CampaignDto campaignUpdate(
            @McpToolParam(description = "The new fields of the campaign.") final CampaignWriteDto campaign) {
        return mapper.toDto(command.update(mapper.toCampaign(campaign), campaign.historyEntry(), support.caller()));
    }

    /**
     * @return the number of objects whose events are sent again.
     */
    @McpTool(name = "campaign_repeat_events", description = "Sends the events of all campaign objects again, for "
            + "systems that missed them.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, group = GROUP)
    public int campaignRepeatEvents() {
        return repeats.repeatAll(support.caller());
    }
}
