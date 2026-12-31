/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.security.CodexMcpCallers;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDetailDto;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapper;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationPageDto;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationWriteDto;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The MCP tools of the system information (ADR-059, ADR-070): the message that the pages show now, for every caller,
 * and the maintenance of the role {@code admin}, which follows {@code /api/admin/system-information}. The system
 * information is the only place that carries the version of the optimistic locking (ADR-059).
 */
public class CodexSystemInformationTools {
    /** The default size of a page, as in the REST API of the system information. */
    static final int DEFAULT_PAGE_SIZE = 20;
    /** The largest size of a page, as in the REST API of the system information. */
    static final int MAX_PAGE_SIZE = 100;
    private static final String TEXTS = "The texts by language, for example {\"en\": \"…\", \"de\": \"…\"}.";
    private static final String START = "The start as ISO 8601 date and time with offset; absent for now.";
    private static final String END = "The end as ISO 8601 date and time with offset; absent for no end.";

    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final CodexSystemInformationCallers callers;
    private final SystemInformationDtoMapper mapper;
    private final String defaultLanguage;
    private final Clock clock;

    /**
     * @param query           the query of the system information.
     * @param command         the changes of the system information.
     * @param callers         the callers of the system information.
     * @param mapper          the mapper of the REST API of the system information.
     * @param defaultLanguage the default language of the system information.
     * @param clock           the clock of the state of a message.
     */
    public CodexSystemInformationTools(final SystemInformationQuery query, final SystemInformationCommand command,
                                       final CodexSystemInformationCallers callers,
                                       final SystemInformationDtoMapper mapper, final String defaultLanguage,
                                       final Clock clock) {
        this.query = query;
        this.command = command;
        this.callers = callers;
        this.mapper = mapper;
        this.defaultLanguage = defaultLanguage;
        this.clock = clock;
    }

    /**
     * @return the system information that the pages show now.
     */
    @McpTool(name = "system_information_current", description = "Shows the system information that the pages of the"
            + " Torg Codex show now, for example a planned maintenance.",
            annotations = @McpTool.McpAnnotations(title = "Current system information", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.CurrentSystemInformation systemInformationCurrent() {
        return new CodexMcpResults.CurrentSystemInformation(query.findShown().map(this::detail).orElse(null));
    }

    /**
     * @param page the page, or {@code null}.
     * @param size the size of the page, or {@code null}.
     * @return the messages, newest first.
     */
    @McpTool(name = "system_information_list", description = "Lists all messages of the system information, newest"
            + " first.",
            annotations = @McpTool.McpAnnotations(title = "List the system information", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN)
    public SystemInformationPageDto systemInformationList(
            @McpToolParam(description = "The page, from 0.", required = false) final Integer page,
            @McpToolParam(description = "The size of the page, at most 100.", required = false) final Integer size) {
        return mapper.toPage(query.findHistory(Objects.requireNonNullElse(page, 0),
                Math.min(Objects.requireNonNullElse(size, DEFAULT_PAGE_SIZE), MAX_PAGE_SIZE), callers.current()),
                defaultLanguage);
    }

    /**
     * @param id the message.
     * @return the message with its version.
     */
    @McpTool(name = "system_information_get", description = "Shows a message of the system information with the"
            + " version that system_information_edit needs.",
            annotations = @McpTool.McpAnnotations(title = "Show a system information", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN)
    public SystemInformationDetailDto systemInformationGet(
            @McpToolParam(description = "The id of the message.") final UUID id) {
        return query.findById(id, callers.current()).map(this::detail).orElseThrow(McpToolException::notFound);
    }

    /**
     * @param texts the texts by language.
     * @param start the start, or {@code null}.
     * @param end   the end, or {@code null}.
     * @return the published message.
     */
    @McpTool(name = "system_information_publish", description = "Publishes a new message of the system information;"
            + " it replaces the current one.",
            annotations = @McpTool.McpAnnotations(title = "Publish a system information", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true)
    public SystemInformationDetailDto systemInformationPublish(
            @McpToolParam(description = TEXTS) final Map<String, String> texts,
            @McpToolParam(description = START, required = false) final String start,
            @McpToolParam(description = END, required = false) final String end) {
        return detail(command.publish(mapper.toDraft(new SystemInformationWriteDto(texts, start, end, null)),
                callers.current()));
    }

    /**
     * @param id      the message.
     * @param version the version that the caller read (ADR-059).
     * @param texts   the texts by language.
     * @param start   the start, or {@code null}.
     * @param end     the end, or {@code null}.
     * @return the changed message.
     */
    @McpTool(name = "system_information_edit", description = "Changes a message of the system information. Pass the"
            + " version of system_information_get; a change in between answers conflict.",
            annotations = @McpTool.McpAnnotations(title = "Change a system information", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true)
    public SystemInformationDetailDto systemInformationEdit(
            @McpToolParam(description = "The id of the message.") final UUID id,
            @McpToolParam(description = "The version of the message from system_information_get.") final Long version,
            @McpToolParam(description = TEXTS) final Map<String, String> texts,
            @McpToolParam(description = START, required = false) final String start,
            @McpToolParam(description = END, required = false) final String end) {
        return detail(command.edit(id, version,
                mapper.toDraft(new SystemInformationWriteDto(texts, start, end, version)), callers.current()));
    }

    /**
     * @param id      the current message.
     * @param confirm the id again.
     * @return the confirmation.
     */
    @McpTool(name = "system_information_withdraw", description = "Withdraws the current message of the system"
            + " information at once. Pass its id and repeat it in confirm.",
            annotations = @McpTool.McpAnnotations(title = "Withdraw the system information", readOnlyHint = false,
                    destructiveHint = true, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.ADMIN, write = true, confirm = "id")
    public CodexMcpResults.Done systemInformationWithdraw(
            @McpToolParam(description = "The id of the current message.") final UUID id,
            @McpToolParam(description = "The id of the current message again, to confirm.") final String confirm) {
        boolean current = query.findCurrent().map(SystemInformation::getId).filter(id::equals).isPresent();
        if (!current || command.withdraw(callers.current()).isEmpty()) {
            throw McpToolException.notFound();
        }
        return new CodexMcpResults.Done(id.toString(), "withdrawn");
    }

    private SystemInformationDetailDto detail(final SystemInformation message) {
        return mapper.toDetail(message, OffsetDateTime.now(clock));
    }
}
