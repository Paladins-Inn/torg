/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.MissionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.MissionWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The MCP tools of the missions (ADR-070), like the REST API at {@code /api/mission}: published missions are public,
 * {@code ORGA} and {@code ADMIN} create, change, delete, and restore missions; the use cases decide which missions a
 * caller sees.
 */
@Component
@RequiredArgsConstructor
public class MissionMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.missions.enabled}. */
    public static final String GROUP = "missions";

    private final MissionQuery query;
    private final MissionCommand command;
    private final BriefingQuery briefings;
    private final MissionApiMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param faction        the faction; {@code null} for the default faction.
     * @param text           text searched in the name.
     * @param includeDeleted whether deleted missions are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of missions.
     */
    @McpTool(name = "missions_search", description = "Searches the missions of a faction that the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public MissionPageDto missionsSearch(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "Text searched in the name.", required = false) final String text,
            @McpToolParam(description = "Whether deleted missions are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toPage(query.search(support.getFactions().resolve(faction),
                new MissionFilter(DcisMcpSupport.text(text), DcisMcpSupport.flag(includeDeleted)),
                DcisMcpSupport.page(page, size), support.caller()), support.getContextPath());
    }

    /**
     * @param id             the id of the mission.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether a deleted mission is shown.
     * @return the mission.
     */
    @McpTool(name = "mission_get", description = "Shows a mission.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public MissionDetailDto missionGet(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether a deleted mission is shown.", required = false)
            final Boolean includeDeleted) {
        return mapper.toDetail(require(id, faction, DcisMcpSupport.flag(includeDeleted), support.caller()),
                support.getContextPath());
    }

    /**
     * @param faction the faction of the new mission.
     * @param mission the fields of the new mission.
     * @return the created mission.
     */
    @McpTool(name = "mission_create", description = "Creates a mission.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public MissionDetailDto missionCreate(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The fields of the new mission.") final MissionWriteDto mission) {
        Mission draft = query.newMission(support.getFactions().resolve(faction));
        Mission saved = command.create(mapper.apply(mission, draft, support.getContextPath()).toBuilder().version(null)
                .build(), mission.historyEntry(), support.caller());
        return mapper.toDetail(saved, support.getContextPath());
    }

    /**
     * @param id      the id of the mission.
     * @param faction the faction named by the caller.
     * @param mission the new fields.
     * @return the changed mission.
     */
    @McpTool(name = "mission_update", description = "Changes a mission.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public MissionDetailDto missionUpdate(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The new fields.") final MissionWriteDto mission) {
        OperativeCaller caller = support.caller();
        Mission stored = require(id, faction, false, caller);
        return mapper.toDetail(command.update(faction, id, mapper.apply(mission, stored, support.getContextPath()),
                null, mission.historyEntry(), caller), support.getContextPath());
    }

    /**
     * @param id       the id of the mission.
     * @param faction  the faction named by the caller.
     * @param factions the slugs of the factions of the mission.
     * @return the changed mission.
     */
    @McpTool(name = "mission_assign_factions", description = "Sets the factions of a mission.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public MissionDetailDto missionAssignFactions(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The slugs of the factions.") final List<String> factions) {
        return mapper.toDetail(command.assignFactions(faction, id,
                new LinkedHashSet<>(Objects.requireNonNullElse(factions, List.of())), support.caller()),
                support.getContextPath());
    }

    /**
     * @param id      the id of the mission.
     * @param faction the faction named by the caller.
     * @param confirm the id of the mission again.
     * @return the id of the deleted mission.
     */
    @McpTool(name = "mission_delete", description = "Deletes a mission; mission_restore brings it back. Needs "
            + "confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, confirm = "id", group = GROUP)
    public String missionDelete(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The exact id of the mission, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(faction, id, support.caller());
        return id.toString();
    }

    /**
     * @param id      the id of the mission.
     * @param faction the faction named by the caller.
     * @return the restored mission.
     */
    @McpTool(name = "mission_restore", description = "Restores a deleted mission.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public MissionDetailDto missionRestore(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        return mapper.toDetail(command.restore(faction, id, support.caller()), support.getContextPath());
    }

    /**
     * @param id      the id of the mission.
     * @param faction the faction of the briefings.
     * @return the operatives with a confirmed registration for a briefing of the mission that the caller may see.
     */
    @McpTool(name = "mission_operatives", description = "Lists the operatives that took part in briefings of a "
            + "mission, as far as the caller may see them.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public List<ParticipantTile> missionOperatives(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction) {
        return briefings.operativesOfMission(id, support.getFactions().resolve(faction), support.caller());
    }

    /**
     * @param id      the id of the mission.
     * @param faction the faction of the briefings.
     * @return the commanders of the briefings of the mission that the caller may see.
     */
    @McpTool(name = "mission_commanders", description = "Lists the commanders of the briefings of a mission, as far "
            + "as the caller may see them.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public List<ProfileName> missionCommanders(
            @McpToolParam(description = "The id of the mission.") final UUID id,
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction) {
        return briefings.commandersOfMission(id, support.getFactions().resolve(faction), support.caller());
    }

    private Mission require(final UUID id, final String faction, final boolean includeDeleted,
                            final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, includeDeleted, caller)
                .orElseThrow(() -> new MissionNotFoundException(faction, id));
    }
}
