/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.BriefingPageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.ReportPageDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileBlacklistDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileCommanderFactionsDto;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileActivityApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileExtensionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The MCP tools of the DCIS parts of a user profile (ADR-056, ADR-070), like the REST API below
 * {@code /api/user-profile/{id}}: the operatives and the commander factions are public like the profile; the briefings
 * and reports of a commander and the blacklist need a sign-in; the use cases decide who sees a hidden profile and who
 * changes the blacklist and the commander factions.
 */
@Component
@RequiredArgsConstructor
public class ProfileExtensionMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.profiles.enabled}. */
    public static final String GROUP = ProfileMcpTools.GROUP;

    private final UserProfileQuery profiles;
    private final UserProfileCommand command;
    private final OperativeQuery operatives;
    private final ActivityQuery activities;
    private final OperativeApiMapper operativeMapper;
    private final UserProfileActivityApiMapper activityMapper;
    private final UserProfileExtensionApiMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param id      the id of the profile.
     * @param faction the faction; {@code null} for the default faction.
     * @param page    the zero-based page.
     * @param size    the page size.
     * @return the operatives of the profile.
     */
    @McpTool(name = "profile_operatives", description = "Lists the operatives of a user profile in a faction.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public OperativePageDto profileOperatives(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        OperativeCaller caller = support.caller();
        profiles.get(id, caller);
        return operativeMapper.toPage(operatives.findByOwner(support.getFactions().resolve(faction), id,
                DcisMcpSupport.page(page, size)), support.api(caller));
    }

    /**
     * @param id             the id of the profile.
     * @param faction        the faction; {@code null} for the default faction.
     * @param includeDeleted whether deleted briefings are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return the briefings that the profile commands.
     */
    @McpTool(name = "profile_briefings", description = "Lists the briefings that a user profile commands.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public BriefingPageDto profileBriefings(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "Whether deleted briefings are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        OperativeCaller caller = support.caller();
        profiles.get(id, caller);
        return activityMapper.toBriefingPage(activities.briefingsOfCommander(support.getFactions().resolve(faction),
                id, DcisMcpSupport.flag(includeDeleted), DcisMcpSupport.page(page, size), caller));
    }

    /**
     * @param id             the id of the profile.
     * @param faction        the faction; {@code null} for the default faction.
     * @param includeDeleted whether deleted reports are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return the reports that the profile commands.
     */
    @McpTool(name = "profile_reports", description = "Lists the reports that a user profile commands.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public ReportPageDto profileReports(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "Whether deleted reports are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        OperativeCaller caller = support.caller();
        profiles.get(id, caller);
        return activityMapper.toReportPage(activities.reportsOfCommander(support.getFactions().resolve(faction),
                id, DcisMcpSupport.flag(includeDeleted), DcisMcpSupport.page(page, size), caller));
    }

    /**
     * @param id the id of the profile.
     * @return the factions in which the profile commands.
     */
    @McpTool(name = "profile_commander_factions", description = "Lists the factions in which a user profile "
            + "commands.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public UserProfileCommanderFactionsDto profileCommanderFactions(
            @McpToolParam(description = "The id of the profile.") final UUID id) {
        return mapper.toCommanderFactions(profiles.get(id, support.caller()));
    }

    /**
     * @param id       the id of the profile.
     * @param factions the slugs of the factions.
     * @return the new commander factions.
     */
    @McpTool(name = "profile_commander_factions_update", description = "Sets the factions in which a user profile "
            + "commands.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public UserProfileCommanderFactionsDto profileCommanderFactionsUpdate(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The slugs of the factions.") final List<String> factions) {
        return mapper.toCommanderFactions(command.updateCommanderFactions(id,
                Set.copyOf(Objects.requireNonNullElse(factions, List.of())), null, support.caller()));
    }

    /**
     * @param id the id of the profile.
     * @return the profiles on the blacklist of the profile.
     */
    @McpTool(name = "profile_blacklist", description = "Shows the blacklist of a user profile: the people the owner "
            + "does not play with.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public UserProfileBlacklistDto profileBlacklist(@McpToolParam(description = "The id of the profile.") final UUID id) {
        OperativeCaller caller = support.caller();
        profiles.get(id, caller);
        return mapper.toBlacklist(profiles.blacklisted(id, caller));
    }

    /**
     * @param id           the id of the profile.
     * @param blacklist    the ids of the profiles on the blacklist.
     * @param historyEntry the text of the history entry.
     * @return the new blacklist.
     */
    @McpTool(name = "profile_blacklist_update", description = "Sets the blacklist of a user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public UserProfileBlacklistDto profileBlacklistUpdate(
            @McpToolParam(description = "The id of the profile.") final UUID id,
            @McpToolParam(description = "The ids of the profiles on the blacklist.") final List<UUID> blacklist,
            @McpToolParam(description = "The text of the history entry.", required = false) final String historyEntry) {
        OperativeCaller caller = support.caller();
        command.updateBlacklist(id, Set.copyOf(Objects.requireNonNullElse(blacklist, List.of())), null, historyEntry,
                caller);
        return mapper.toBlacklist(profiles.blacklisted(id, caller));
    }
}
