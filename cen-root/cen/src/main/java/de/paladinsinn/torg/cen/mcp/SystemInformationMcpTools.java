/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.mcp.dto.SystemInformationMcpWriteDto;
import de.paladinsinn.torg.cen.mcp.dto.SystemInformationShownMcpDto;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDetailDto;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapper;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapperImpl;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationPageDto;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationWriteDto;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The MCP tools of the system information of Core Earth News (ADR-059, ADR-070): everyone reads the message that the
 * bar shows; only an administrator reads the current message, the history, and a single message, and publishes,
 * edits, and withdraws messages, like the admin pages below {@code /admin/system-information}. Editing names the
 * version of the message: the one exception to the rule of the technical versions (ADR-006, ADR-059).
 */
@Component
public class SystemInformationMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.system-information.enabled}. */
    public static final String GROUP = "system-information";

    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final SystemInformationDtoMapper mapper;
    private final TorgSystemInformationProperties properties;
    private final CenMcpSupport support;
    private final Clock clock;

    /**
     * @param query      the query of the system information.
     * @param command    the command of the system information.
     * @param properties the options of the system information.
     * @param support    the support of the tools.
     * @param clock      the clock of the timestamps.
     */
    // Explicit constructor: torg-content provides no bean of its mapper, so the tools create it like its controller.
    @Autowired
    public SystemInformationMcpTools(final SystemInformationQuery query, final SystemInformationCommand command,
                                     final TorgSystemInformationProperties properties, final CenMcpSupport support,
                                     final Clock clock) {
        this(query, command, new SystemInformationDtoMapperImpl(), properties, support, clock);
    }

    /**
     * @param query      the query of the system information.
     * @param command    the command of the system information.
     * @param mapper     the mapper of the REST API of torg-content.
     * @param properties the options of the system information.
     * @param support    the support of the tools.
     * @param clock      the clock of the timestamps.
     */
    SystemInformationMcpTools(final SystemInformationQuery query, final SystemInformationCommand command,
                              final SystemInformationDtoMapper mapper,
                              final TorgSystemInformationProperties properties, final CenMcpSupport support,
                              final Clock clock) {
        this.query = query;
        this.command = command;
        this.mapper = mapper;
        this.properties = properties;
        this.support = support;
        this.clock = clock;
    }

    /**
     * @return the message that the bar shows now; {@code not_found} without one.
     */
    @McpTool(name = "system_information_shown", description = "Shows the system information that Core Earth News "
            + "shows to every visitor now.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public SystemInformationShownMcpDto systemInformationShown() {
        SystemInformationDetailDto shown = query.findShown().map(message -> mapper.toDetail(message, now()))
                .orElseThrow(McpToolException::notFound);
        return new SystemInformationShownMcpDto(shown.texts(), shown.start(), shown.end());
    }

    /**
     * @return the current message with its version; {@code not_found} without one.
     */
    @McpTool(name = "system_information_current", description = "Shows the current system information with its "
            + "version, which an edit names.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.ADMIN, group = GROUP)
    public SystemInformationDetailDto systemInformationCurrent() {
        return query.findCurrent().map(message -> mapper.toDetail(message, now()))
                .orElseThrow(McpToolException::notFound);
    }

    /**
     * @param page the page, counted from 1.
     * @param size the page size.
     * @return a page of the messages.
     */
    @McpTool(name = "system_information_history", description = "Lists the system information messages, the newest "
            + "first.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.ADMIN, group = GROUP)
    public SystemInformationPageDto systemInformationHistory(
            @McpToolParam(description = "The page, counted from 1.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toPage(query.findHistory(CenMcpSupport.page(page) - 1, CenMcpSupport.size(size),
                support.systemInformationCaller()), SystemInformationPolicy.language(properties.getDefaultLanguage()));
    }

    /**
     * @param id the id of the message.
     * @return the message.
     */
    @McpTool(name = "system_information_get", description = "Shows a system information message.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.ADMIN, group = GROUP)
    public SystemInformationDetailDto systemInformationGet(
            @McpToolParam(description = "The id of the message.") final UUID id) {
        return query.findById(id, support.systemInformationCaller()).map(message -> mapper.toDetail(message, now()))
                .orElseThrow(() -> new SystemInformationNotFoundException(id));
    }

    /**
     * @param message the texts by language, the start, and the end.
     * @return the published message.
     */
    @McpTool(name = "system_information_publish", description = "Publishes a new system information message; it "
            + "replaces the current one.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public SystemInformationDetailDto systemInformationPublish(
            @McpToolParam(description = "The texts by language tag, the start, and the end (ISO 8601).")
            final SystemInformationMcpWriteDto message) {
        return mapper.toDetail(command.publish(mapper.toDraft(rest(message)), support.systemInformationCaller()),
                now());
    }

    /**
     * @param id      the id of the message.
     * @param message the texts, the start, the end, and the version the caller read.
     * @return the edited message.
     */
    @McpTool(name = "system_information_edit", description = "Edits a system information message; it names the "
            + "version read with system_information_get.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, group = GROUP)
    public SystemInformationDetailDto systemInformationEdit(
            @McpToolParam(description = "The id of the message.") final UUID id,
            @McpToolParam(description = "The texts, the start, the end, and the version.")
            final SystemInformationMcpWriteDto message) {
        return mapper.toDetail(command.edit(id, message.version(), mapper.toDraft(rest(message)),
                support.systemInformationCaller()), now());
    }

    /**
     * @param id      the id of the current message.
     * @param confirm the id of the current message again.
     * @return the id of the withdrawn message.
     */
    @McpTool(name = "system_information_withdraw", description = "Withdraws the current system information message. "
            + "Needs its id and confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.ADMIN, write = true, confirm = "id", group = GROUP)
    public String systemInformationWithdraw(
            @McpToolParam(description = "The id of the current message.") final UUID id,
            @McpToolParam(description = "The exact id of the message, to confirm.", required = false)
            final String confirm) {
        SystemInformation current = query.findCurrent().orElseThrow(McpToolException::notFound);
        if (!current.getId().equals(id)) {
            throw McpToolException.conflict();
        }
        command.withdraw(support.systemInformationCaller());
        return id.toString();
    }

    private static SystemInformationWriteDto rest(final SystemInformationMcpWriteDto message) {
        return new SystemInformationWriteDto(message.texts(), message.start(), message.end(), message.version());
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
