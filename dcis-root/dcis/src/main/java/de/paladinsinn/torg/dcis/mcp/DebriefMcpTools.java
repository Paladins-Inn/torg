/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.application.port.in.DebriefCommand;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The MCP tools of the debriefs of the briefings (ADR-070), like the pages below {@code /debriefs}: a signed-in caller
 * sees the debriefs and the personal ratings the use case shows; the commander of the briefing writes the debrief.
 */
@Component
@RequiredArgsConstructor
public class DebriefMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.debriefs.enabled}. */
    public static final String GROUP = "debriefs";

    private final DebriefQuery query;
    private final DebriefCommand command;
    private final DcisMcpMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param faction        the faction; {@code null} for the default faction.
     * @param mission        the id of a mission.
     * @param includeDeleted whether deleted debriefs are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of debriefs that the caller may see.
     */
    @McpTool(name = "debriefs_search", description = "Searches the debriefs of a faction that the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public McpPage<DebriefMcpDto> debriefsSearch(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The id of a mission.", required = false) final UUID mission,
            @McpToolParam(description = "Whether deleted debriefs are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toPage(query.search(support.getFactions().resolve(faction),
                new DebriefFilter(mission, DcisMcpSupport.flag(includeDeleted)), DcisMcpSupport.page(page, size),
                support.caller()), mapper::toDebrief);
    }

    /**
     * @param id             the id of the debrief.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether a deleted debrief is shown.
     * @return the debrief.
     */
    @McpTool(name = "debrief_get", description = "Shows a debrief with the personal ratings the caller may read.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public DebriefMcpDto debriefGet(
            @McpToolParam(description = "The id of the debrief.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether a deleted debrief is shown.", required = false)
            final Boolean includeDeleted) {
        return mapper.toDebrief(require(id, faction, DcisMcpSupport.flag(includeDeleted), support.caller()));
    }

    /**
     * @param briefing the id of the briefing.
     * @param faction  the faction named by the caller.
     * @return the debrief of the briefing.
     */
    @McpTool(name = "debrief_of_briefing", description = "Shows the debrief of a briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public DebriefMcpDto debriefOfBriefing(
            @McpToolParam(description = "The id of the briefing.") final UUID briefing,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        return mapper.toDebrief(query.findByBriefing(briefing, faction, support.caller())
                .orElseThrow(() -> new DebriefNotFoundException(faction, briefing)));
    }

    /**
     * @param briefing the id of the briefing.
     * @param faction  the faction named by the caller.
     * @param debrief  the fields of the debrief with the personal ratings.
     * @return the created debrief.
     */
    @McpTool(name = "debrief_create", description = "Writes the debrief of a briefing with the personal ratings of "
            + "the confirmed operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public DebriefMcpDto debriefCreate(
            @McpToolParam(description = "The id of the briefing.") final UUID briefing,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The fields of the debrief.") final DebriefMcpWriteDto debrief) {
        return mapper.toDebrief(command.create(faction, briefing, mapper.debrief(debrief), debrief.historyEntry(),
                support.caller()));
    }

    /**
     * @param id      the id of the debrief.
     * @param faction the faction named by the caller.
     * @param debrief the new fields with the personal ratings.
     * @return the changed debrief.
     */
    @McpTool(name = "debrief_update", description = "Changes a debrief.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public DebriefMcpDto debriefUpdate(
            @McpToolParam(description = "The id of the debrief.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The new fields.") final DebriefMcpWriteDto debrief) {
        return mapper.toDebrief(command.update(faction, id, mapper.debrief(debrief), debrief.historyEntry(),
                support.caller()));
    }

    /**
     * @param id      the id of the debrief.
     * @param faction the faction named by the caller.
     * @param confirm the id of the debrief again.
     * @return the id of the deleted debrief.
     */
    @McpTool(name = "debrief_delete", description = "Deletes a debrief; debrief_restore brings it back. Needs confirm "
            + "with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = GROUP)
    public String debriefDelete(
            @McpToolParam(description = "The id of the debrief.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The exact id, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(faction, id, support.caller());
        return id.toString();
    }

    /**
     * @param id      the id of the debrief.
     * @param faction the faction named by the caller.
     * @return the restored debrief.
     */
    @McpTool(name = "debrief_restore", description = "Restores a deleted debrief.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public DebriefMcpDto debriefRestore(
            @McpToolParam(description = "The id of the debrief.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        OperativeCaller caller = support.caller();
        command.restore(faction, id, caller);
        return mapper.toDebrief(require(id, faction, false, caller));
    }

    private Debrief require(final UUID id, final String faction, final boolean includeDeleted,
                            final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, includeDeleted, caller)
                .orElseThrow(() -> new DebriefNotFoundException(faction, id));
    }
}
