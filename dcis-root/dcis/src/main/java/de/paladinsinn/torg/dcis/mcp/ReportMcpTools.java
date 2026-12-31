/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpWriteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The MCP tools of the reports and their registrations (ADR-070), like the pages below {@code /reports}: a signed-in
 * caller sees the reports the use case shows; the use cases decide who creates, changes, deletes, confirms, declines,
 * and rates.
 */
@Component
@RequiredArgsConstructor
public class ReportMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.reports.enabled}. */
    public static final String GROUP = "reports";

    private final ReportQuery query;
    private final ReportCommand command;
    private final DcisMcpMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param faction        the faction; {@code null} for the default faction.
     * @param commander      the id of the user profile of a commander.
     * @param from           the earliest date.
     * @param to             the latest date.
     * @param includeDeleted whether deleted reports are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of reports that the caller may see.
     */
    @McpTool(name = "reports_search", description = "Searches the reports of a faction that the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    @SuppressWarnings("java:S107") // a search takes its filter parameters
    public McpPage<ReportMcpDto> reportsSearch(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The id of the user profile of a commander.", required = false)
            final UUID commander,
            @McpToolParam(description = "The earliest date.", required = false) final OffsetDateTime from,
            @McpToolParam(description = "The latest date.", required = false) final OffsetDateTime to,
            @McpToolParam(description = "Whether deleted reports are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toPage(query.search(support.getFactions().resolve(faction),
                new ReportFilter(commander, from, to, DcisMcpSupport.flag(includeDeleted)),
                DcisMcpSupport.page(page, size), support.caller()), report -> mapper.toReport(report, List.of()));
    }

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether a deleted report is shown.
     * @return the report with its registered operatives.
     */
    @McpTool(name = "report_get", description = "Shows a report with its registered operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public ReportMcpDto reportGet(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether a deleted report is shown.", required = false)
            final Boolean includeDeleted) {
        return detail(id, faction, DcisMcpSupport.flag(includeDeleted), support.caller());
    }

    /**
     * @param report the fields of the new report.
     * @return the created report.
     */
    @McpTool(name = "report_create", description = "Creates a report of a game without a briefing; the caller is its "
            + "commander.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public ReportMcpDto reportCreate(
            @McpToolParam(description = "The fields of the new report.") final ReportMcpWriteDto report) {
        OperativeCaller caller = support.caller();
        Report saved = command.create(mapper.report(report, Report.builder().build(),
                support.getFactions().resolve(report.faction()), support.getContextPath()), report.historyEntry(),
                caller);
        return detail(saved.getId(), null, false, caller);
    }

    /**
     * @param id      the id of the report.
     * @param faction the faction named by the caller.
     * @param report  the new fields; the faction stays.
     * @return the changed report.
     */
    @McpTool(name = "report_update", description = "Changes a report; its faction stays.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public ReportMcpDto reportUpdate(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The new fields.") final ReportMcpWriteDto report) {
        OperativeCaller caller = support.caller();
        Report stored = require(id, faction, false, caller);
        command.update(stored.getFaction(), id, mapper.report(report, stored, stored.getFaction(),
                support.getContextPath()), report.historyEntry(), caller);
        return detail(id, null, false, caller);
    }

    /**
     * @param id      the id of the report.
     * @param faction the faction named by the caller.
     * @param confirm the id of the report again.
     * @return the id of the deleted report.
     */
    @McpTool(name = "report_delete", description = "Deletes a report; report_restore brings it back. Needs confirm "
            + "with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = GROUP)
    public String reportDelete(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The exact id, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(faction, id, support.caller());
        return id.toString();
    }

    /**
     * @param id      the id of the report.
     * @param faction the faction named by the caller.
     * @return the restored report.
     */
    @McpTool(name = "report_restore", description = "Restores a deleted report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public ReportMcpDto reportRestore(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        OperativeCaller caller = support.caller();
        command.restore(faction, id, caller);
        return detail(id, faction, false, caller);
    }

    /**
     * @param id        the id of the report.
     * @param faction   the faction named by the caller.
     * @param operative the id of an operative.
     * @return the id of the report.
     */
    @McpTool(name = "report_register", description = "Registers an operative for a report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String reportRegister(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative) {
        command.register(faction, id, operative, support.caller());
        return id.toString();
    }

    /**
     * @param id        the id of the report.
     * @param faction   the faction named by the caller.
     * @param operative the id of the operative.
     * @return the id of the report.
     */
    @McpTool(name = "report_unregister", description = "Removes the registration of an operative from a report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String reportUnregister(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative) {
        command.unregister(faction, id, operative, support.caller());
        return id.toString();
    }

    /**
     * @param id                          the id of the report.
     * @param faction                     the faction named by the caller.
     * @param operative                   the id of the operative.
     * @param factionMismatchAcknowledged whether the commander approves an operative of another faction.
     * @param liftDecline                 whether the caller saw the registration as declined and lifts the decline.
     * @return the id of the report.
     */
    @McpTool(name = "report_confirm", description = "Confirms the registration of an operative for a report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String reportConfirm(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "True if the commander approves an operative of another faction.",
                    required = false) final Boolean factionMismatchAcknowledged,
            @McpToolParam(description = "True if the registration was declined and the decline is lifted.",
                    required = false) final Boolean liftDecline) {
        command.confirm(faction, id, operative, DcisMcpSupport.flag(factionMismatchAcknowledged),
                DcisMcpSupport.flag(liftDecline), support.caller());
        return id.toString();
    }

    /**
     * @param id        the id of the report.
     * @param faction   the faction named by the caller.
     * @param operative the id of the operative.
     * @return the id of the report.
     */
    @McpTool(name = "report_decline", description = "Declines the registration of an operative for a report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String reportDecline(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative) {
        command.decline(faction, id, operative, support.caller());
        return id.toString();
    }

    /**
     * @param id          the id of the report.
     * @param faction     the faction named by the caller.
     * @param operative   the id of a confirmed operative.
     * @param description the description of the performance.
     * @param success     the success level slug.
     * @return the id of the report.
     */
    @McpTool(name = "report_rate_operative", description = "Rates the performance of a confirmed operative in a "
            + "report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public String reportRateOperative(
            @McpToolParam(description = "The id of the report.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the operative.") final UUID operative,
            @McpToolParam(description = "The description of the performance.") final String description,
            @McpToolParam(description = "The success level slug.") final String success) {
        command.debrief(faction, id, operative, description, mapper.level(success), support.caller());
        return id.toString();
    }

    private ReportMcpDto detail(final UUID id, final String faction, final boolean includeDeleted,
                                final OperativeCaller caller) {
        Report report = require(id, faction, includeDeleted, caller);
        return mapper.toReport(report, query.participants(id, faction, includeDeleted, caller));
    }

    private Report require(final UUID id, final String faction, final boolean includeDeleted,
                           final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, includeDeleted, caller)
                .orElseThrow(() -> new ReportNotFoundException(faction, id));
    }
}
