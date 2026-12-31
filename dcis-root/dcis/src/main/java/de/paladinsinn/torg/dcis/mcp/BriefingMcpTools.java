/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.BriefingHandlerBlocksDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeSummaryDto;
import de.paladinsinn.torg.dcis.api.mapper.BriefingHandlerBlockApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.BulletinBoardMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * The MCP tools of the briefings, their registrations, and the blocked handlers (ADR-056, ADR-070), like the pages
 * below {@code /briefings} and the REST API of the blocked handlers: a signed-in caller sees the briefings the use case
 * shows; {@code COMMANDER}, {@code ORGA}, {@code JUDGE}, and {@code ADMIN} create briefings; the use cases decide who
 * changes, deletes, confirms, and declines. The bulletin board is public like the home page.
 */
@Component
@RequiredArgsConstructor
public class BriefingMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.briefings.enabled}. */
    public static final String GROUP = "briefings";

    private final BriefingQuery query;
    private final BriefingCommand command;
    private final BriefingHandlerBlockQuery blocks;
    private final BriefingHandlerBlockCommand blockCommand;
    private final BulletinBoardQuery board;
    private final DcisMcpMapper mapper;
    private final BriefingHandlerBlockApiMapper blockMapper;
    private final OperativeApiMapper operatives;
    private final DcisMcpSupport support;
    private final Clock clock;

    /**
     * @param faction the faction; {@code null} for the default faction.
     * @param page    the zero-based page.
     * @param size    the page size.
     * @return the active notes to operatives and the open briefings of the faction.
     */
    @McpTool(name = "bulletin_board", description = "Shows the bulletin board of a faction: the active notes to "
            + "operatives and the open briefings.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public BulletinBoardMcpDto bulletinBoard(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The zero-based page of the briefings.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        String tenant = support.getFactions().resolve(faction);
        OffsetDateTime now = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC);
        return new BulletinBoardMcpDto(board.activeNotes(tenant, now), mapper.toPage(board.openBriefings(tenant, now,
                DcisMcpSupport.page(page, size), support.caller()), teaser -> teaser));
    }

    /**
     * @param faction        the faction; {@code null} for the default faction.
     * @param mission        the id of a mission.
     * @param commander      the id of the user profile of a commander.
     * @param from           the earliest start.
     * @param to             the latest start.
     * @param includeDeleted whether deleted briefings are listed.
     * @param openPlacesOnly whether only briefings with open places are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of briefings that the caller may see.
     */
    @McpTool(name = "briefings_search", description = "Searches the briefings of a faction that the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    @SuppressWarnings("java:S107") // a search takes its filter parameters
    public McpPage<BriefingMcpDto> briefingsSearch(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The id of a mission.", required = false) final UUID mission,
            @McpToolParam(description = "The id of the user profile of a commander.", required = false)
            final UUID commander,
            @McpToolParam(description = "The earliest start.", required = false) final OffsetDateTime from,
            @McpToolParam(description = "The latest start.", required = false) final OffsetDateTime to,
            @McpToolParam(description = "Whether deleted briefings are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "Whether only briefings with open places are listed.", required = false)
            final Boolean openPlacesOnly,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        BriefingFilter filter = new BriefingFilter(mission, commander, from, to, DcisMcpSupport.flag(includeDeleted),
                DcisMcpSupport.flag(openPlacesOnly));
        return mapper.toPage(query.search(support.getFactions().resolve(faction), filter,
                DcisMcpSupport.page(page, size), support.caller()), briefing -> mapper.toBriefing(briefing, List.of()));
    }

    /**
     * @param id             the id of the briefing.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether a deleted briefing is shown.
     * @return the briefing with its registered operatives.
     */
    @McpTool(name = "briefing_get", description = "Shows a briefing with its registered operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public BriefingMcpDto briefingGet(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether a deleted briefing is shown.", required = false)
            final Boolean includeDeleted) {
        return detail(id, faction, DcisMcpSupport.flag(includeDeleted), support.caller());
    }

    /**
     * @param briefing the fields of the new briefing, with its mission.
     * @return the created briefing.
     */
    @McpTool(name = "briefing_create", description = "Creates a briefing for a mission; the caller is its commander.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"COMMANDER", "ORGA", "JUDGE", "ADMIN"}, write = true,
            group = GROUP)
    public BriefingMcpDto briefingCreate(
            @McpToolParam(description = "The fields of the new briefing.") final BriefingMcpWriteDto briefing) {
        OperativeCaller caller = support.caller();
        Briefing saved = command.create(mapper.briefing(briefing).mission(briefing.mission()).build(),
                briefing.historyEntry(), caller);
        return detail(saved.getId(), null, false, caller);
    }

    /**
     * @param id       the id of the briefing.
     * @param briefing the new fields; the mission stays.
     * @return the changed briefing.
     */
    @McpTool(name = "briefing_update", description = "Changes a briefing; its mission stays.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public BriefingMcpDto briefingUpdate(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The new fields.") final BriefingMcpWriteDto briefing) {
        OperativeCaller caller = support.caller();
        Briefing stored = require(id, null, false, caller);
        command.update(null, id, mapper.briefing(briefing).mission(stored.getMission()).build(),
                briefing.historyEntry(), caller);
        return detail(id, null, false, caller);
    }

    /**
     * @param id      the id of the briefing.
     * @param faction the faction named by the caller.
     * @param confirm the id of the briefing again.
     * @return the id of the deleted briefing.
     */
    @McpTool(name = "briefing_delete", description = "Deletes a briefing; briefing_restore brings it back. Needs "
            + "confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = GROUP)
    public String briefingDelete(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The exact id, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(faction, id, support.caller());
        return id.toString();
    }

    /**
     * @param id      the id of the briefing.
     * @param faction the faction named by the caller.
     * @return the restored briefing.
     */
    @McpTool(name = "briefing_restore", description = "Restores a deleted briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public BriefingMcpDto briefingRestore(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        OperativeCaller caller = support.caller();
        command.restore(faction, id, caller);
        return detail(id, faction, false, caller);
    }

    /**
     * @param id        the id of the briefing.
     * @param faction   the faction named by the caller.
     * @param operative the id of an own operative.
     * @return the id of the briefing.
     */
    @McpTool(name = "briefing_register", description = "Registers an own operative for a briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String briefingRegister(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative) {
        command.register(faction, id, operative, support.caller());
        return id.toString();
    }

    /**
     * @param id        the id of the briefing.
     * @param faction   the faction named by the caller.
     * @param operative the id of the operative.
     * @return the id of the briefing.
     */
    @McpTool(name = "briefing_unregister", description = "Removes the registration of an operative from a briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String briefingUnregister(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative) {
        command.unregister(faction, id, operative, support.caller());
        return id.toString();
    }

    /**
     * @param id                          the id of the briefing.
     * @param faction                     the faction named by the caller.
     * @param operative                   the id of the operative.
     * @param factionMismatchAcknowledged whether the commander approves an operative of another faction.
     * @param liftDecline                 whether the caller saw the registration as declined and lifts the decline.
     * @return the id of the briefing.
     */
    @McpTool(name = "briefing_confirm", description = "Confirms the registration of an operative for a briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String briefingConfirm(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "True if the commander approves an operative of another faction.",
                    required = false) final Boolean factionMismatchAcknowledged,
            @McpToolParam(description = "True if the registration was declined and the decline is lifted.",
                    required = false) final Boolean liftDecline) {
        OperativeCaller caller = support.caller();
        command.confirm(faction, id, operative, DcisMcpSupport.flag(factionMismatchAcknowledged),
                DcisMcpSupport.flag(liftDecline), caller);
        return id.toString();
    }

    /**
     * @param id        the id of the briefing.
     * @param faction   the faction named by the caller.
     * @param operative the id of the operative.
     * @return the id of the briefing.
     */
    @McpTool(name = "briefing_decline", description = "Declines the registration of an operative for a briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String briefingDecline(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative) {
        command.decline(faction, id, operative, support.caller());
        return id.toString();
    }

    /**
     * @param id                          the id of the briefing.
     * @param faction                     the faction named by the caller.
     * @param operative                   the id of the operative.
     * @param factionMismatchAcknowledged whether the commander approves an operative of another faction.
     * @return the id of the briefing.
     */
    @McpTool(name = "briefing_add_operative", description = "Adds an operative to a briefing as its commander.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String briefingAddOperative(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "True if the commander approves an operative of another faction.",
                    required = false) final Boolean factionMismatchAcknowledged) {
        command.add(faction, id, operative, DcisMcpSupport.flag(factionMismatchAcknowledged), support.caller());
        return id.toString();
    }

    /**
     * @param id                 the id of the briefing.
     * @param faction            the faction named by the caller.
     * @param otherFactions      whether the operatives of the other factions are listed.
     * @return the operatives that the caller may add to the briefing.
     */
    @McpTool(name = "briefing_addable_operatives", description = "Lists the operatives that the caller may add to a "
            + "briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public List<OperativeSummaryDto> briefingAddableOperatives(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "True for the operatives of the other factions.", required = false)
            final Boolean otherFactions) {
        OperativeCaller caller = support.caller();
        return operatives.toSummaries(DcisMcpSupport.flag(otherFactions)
                ? query.addableOperativesOfOtherFactions(id, faction, caller)
                : query.addableOperatives(id, faction, caller), support.api(caller));
    }

    /**
     * @param id      the id of the briefing.
     * @param faction the faction named by the caller.
     * @return the blocked handlers and the handlers that may be blocked.
     */
    @McpTool(name = "briefing_blocked_handlers", description = "Lists the handlers blocked from a briefing and the "
            + "handlers that may be blocked.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public BriefingHandlerBlocksDto briefingBlockedHandlers(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        return handlerBlocks(id, faction, support.caller());
    }

    /**
     * @param id      the id of the briefing.
     * @param faction the faction named by the caller.
     * @param handler the id of the user profile of the handler.
     * @param confirm the id of the handler again.
     * @return the blocked handlers and the handlers that may be blocked.
     */
    @McpTool(name = "briefing_block_handler", description = "Blocks a handler from a briefing; the registrations of "
            + "the operatives of the handler are removed. Needs confirm with the exact id of the handler.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"COMMANDER", "JUDGE", "ADMIN"}, write = true,
            confirm = "handler", group = GROUP)
    public BriefingHandlerBlocksDto briefingBlockHandler(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the user profile of the handler.") final UUID handler,
            @McpToolParam(description = "The exact id of the handler, to confirm the block.", required = false)
            final String confirm) {
        OperativeCaller caller = support.caller();
        blockCommand.block(faction, id, handler, caller);
        return handlerBlocks(id, faction, caller);
    }

    /**
     * @param id      the id of the briefing.
     * @param faction the faction named by the caller.
     * @param handler the id of the user profile of the handler.
     * @return the blocked handlers and the handlers that may be blocked.
     */
    @McpTool(name = "briefing_unblock_handler", description = "Lifts the block of a handler from a briefing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"COMMANDER", "JUDGE", "ADMIN"}, write = true, group = GROUP)
    public BriefingHandlerBlocksDto briefingUnblockHandler(
            @McpToolParam(description = "The id of the briefing.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the user profile of the handler.") final UUID handler) {
        OperativeCaller caller = support.caller();
        blockCommand.unblock(faction, id, handler, caller);
        return handlerBlocks(id, faction, caller);
    }

    private BriefingHandlerBlocksDto handlerBlocks(final UUID id, final String faction, final OperativeCaller caller) {
        return blockMapper.toBlocks(blocks.blockedHandlers(faction, id, caller),
                blocks.blockableHandlers(faction, id, caller));
    }

    private BriefingMcpDto detail(final UUID id, final String faction, final boolean includeDeleted,
                                  final OperativeCaller caller) {
        Briefing briefing = require(id, faction, includeDeleted, caller);
        return mapper.toBriefing(briefing, query.participants(id, faction, includeDeleted, caller));
    }

    private Briefing require(final UUID id, final String faction, final boolean includeDeleted,
                             final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, includeDeleted, caller)
                .orElseThrow(() -> new BriefingNotFoundException(faction, id));
    }
}
