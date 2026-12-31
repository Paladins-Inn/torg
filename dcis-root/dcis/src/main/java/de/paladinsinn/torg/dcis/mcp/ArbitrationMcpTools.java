/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationConcludeDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationDetailDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationMayStartDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationPageDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.ArbitrationApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

/**
 * The MCP tools of the arbitrations (ADR-060, ADR-070), like the REST API at {@code /api/arbitration}: every signed-in
 * caller reads the arbitrations the use case shows and starts one; {@code JUDGE} and {@code ADMIN} change, conclude, and
 * restore them and keep the arbitration-blocklist; only {@code ADMIN} deletes an arbitration and assigns its judge by
 * hand.
 */
@Component
@RequiredArgsConstructor
public class ArbitrationMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.arbitrations.enabled}. */
    public static final String GROUP = "arbitrations";

    private final ArbitrationQuery query;
    private final ArbitrationCommand command;
    private final ArbitrationApiMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param includeConcluded whether concluded arbitrations are listed.
     * @param includeDeleted   whether deleted arbitrations are listed.
     * @param page             the zero-based page.
     * @param size             the page size.
     * @return a page of arbitrations that the caller may see.
     */
    @McpTool(name = "arbitrations_search", description = "Lists the arbitrations that the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public ArbitrationPageDto arbitrationsSearch(
            @McpToolParam(description = "Whether concluded arbitrations are listed.", required = false)
            final Boolean includeConcluded,
            @McpToolParam(description = "Whether deleted arbitrations are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toPage(query.search(new ArbitrationFilter(DcisMcpSupport.flag(includeConcluded),
                DcisMcpSupport.flag(includeDeleted)), DcisMcpSupport.page(page, size), support.caller()));
    }

    /**
     * @param id             the id of the arbitration.
     * @param includeDeleted whether a deleted arbitration is shown.
     * @return the arbitration.
     */
    @McpTool(name = "arbitration_get", description = "Shows an arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public ArbitrationDetailDto arbitrationGet(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "Whether a deleted arbitration is shown.", required = false)
            final Boolean includeDeleted) {
        return mapper.toDetail(require(id, DcisMcpSupport.flag(includeDeleted), support.caller()));
    }

    /**
     * @param type   the type of the subject: debrief, report, judge, or blocklist_entry.
     * @param id     the id of the subject.
     * @param first  the first profile of a blocklist entry.
     * @param second the second profile of a blocklist entry.
     * @return whether the caller may start an arbitration about the subject.
     */
    @McpTool(name = "arbitration_may_start", description = "Tells whether the caller may start an arbitration about "
            + "a debrief, a report, a judge, or a blocklist entry.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public ArbitrationMayStartDto arbitrationMayStart(
            @McpToolParam(description = "The type: debrief, report, judge, or blocklist_entry.") final String type,
            @McpToolParam(description = "The id of the subject.") final UUID id,
            @McpToolParam(description = "The first profile of a blocklist entry.", required = false) final UUID first,
            @McpToolParam(description = "The second profile of a blocklist entry.", required = false)
            final UUID second) {
        ArbitrationSubjectType subject = ArbitrationSubjectType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        return new ArbitrationMayStartDto(query.mayStart(new ArbitrationSubject(subject, id, first, second),
                support.caller()));
    }

    /**
     * @param arbitration the fields of the new arbitration.
     * @return the created arbitration.
     */
    @McpTool(name = "arbitration_create", description = "Starts an arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationCreate(
            @McpToolParam(description = "The fields of the new arbitration.") final ArbitrationWriteDto arbitration) {
        return mapper.toDetail(command.create(mapper.toDraft(arbitration), arbitration.historyEntry(),
                support.caller()));
    }

    /**
     * @param id          the id of the arbitration.
     * @param arbitration the new fields.
     * @return the changed arbitration.
     */
    @McpTool(name = "arbitration_update", description = "Changes an arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"JUDGE", "ADMIN"}, write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationUpdate(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "The new fields.") final ArbitrationWriteDto arbitration) {
        OperativeCaller caller = support.caller();
        Arbitration stored = require(id, false, caller);
        return mapper.toDetail(command.update(id, mapper.apply(arbitration, stored), null,
                arbitration.historyEntry(), caller));
    }

    /**
     * @param id         the id of the arbitration.
     * @param conclusion the judgment, the state the caller saw, and the history entry.
     * @return the concluded arbitration.
     */
    @McpTool(name = "arbitration_conclude", description = "Concludes an arbitration with the judgment.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"JUDGE", "ADMIN"}, write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationConclude(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "The judgment and the state the caller saw.")
            final ArbitrationConcludeDto conclusion) {
        return mapper.toDetail(command.conclude(id, conclusion.judgment(), mapper.toShown(conclusion.expected()),
                conclusion.historyEntry(), support.caller()));
    }

    /**
     * @param id            the id of the arbitration.
     * @param judge         the id of the user profile of the new judge; {@code null} to remove the judge.
     * @param expectedJudge the judge the caller saw; {@code null} for none.
     * @return the changed arbitration.
     */
    @McpTool(name = "arbitration_assign_judge", description = "Assigns the judge of an arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationAssignJudge(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "The id of the user profile of the new judge.", required = false)
            final UUID judge,
            @McpToolParam(description = "The id of the judge the caller saw.", required = false)
            final UUID expectedJudge) {
        return mapper.toDetail(command.assignJudge(id, judge, expectedJudge, support.caller()));
    }

    /**
     * @param id     the id of the arbitration.
     * @param first  the first user profile.
     * @param second the second user profile.
     * @return the changed arbitration.
     */
    @McpTool(name = "arbitration_block_add", description = "Adds a pair of user profiles to the arbitration-blocklist "
            + "of an arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"JUDGE", "ADMIN"}, write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationBlockAdd(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "The first user profile.") final UUID first,
            @McpToolParam(description = "The second user profile.") final UUID second) {
        return mapper.toDetail(command.addBlock(id, first, second, support.caller()));
    }

    /**
     * @param id     the id of the arbitration.
     * @param first  the first user profile.
     * @param second the second user profile.
     * @return the changed arbitration.
     */
    @McpTool(name = "arbitration_block_remove", description = "Removes a pair of user profiles from the "
            + "arbitration-blocklist of an arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"JUDGE", "ADMIN"}, write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationBlockRemove(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "The first user profile.") final UUID first,
            @McpToolParam(description = "The second user profile.") final UUID second) {
        return mapper.toDetail(command.removeBlock(id, first, second, support.caller()));
    }

    /**
     * @param id      the id of the arbitration.
     * @param confirm the id of the arbitration again.
     * @return the id of the deleted arbitration.
     */
    @McpTool(name = "arbitration_delete", description = "Deletes an arbitration; arbitration_restore brings it back. "
            + "Needs confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = "ADMIN", write = true, confirm = "id", group = GROUP)
    public String arbitrationDelete(
            @McpToolParam(description = "The id of the arbitration.") final UUID id,
            @McpToolParam(description = "The exact id, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(id, support.caller());
        return id.toString();
    }

    /**
     * @param id the id of the arbitration.
     * @return the restored arbitration.
     */
    @McpTool(name = "arbitration_restore", description = "Restores a deleted arbitration.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"JUDGE", "ADMIN"}, write = true, group = GROUP)
    public ArbitrationDetailDto arbitrationRestore(
            @McpToolParam(description = "The id of the arbitration.") final UUID id) {
        return mapper.toDetail(command.restore(id, support.caller()));
    }

    private Arbitration require(final UUID id, final boolean includeDeleted, final OperativeCaller caller) {
        return query.findById(id, includeDeleted, caller).orElseThrow(() -> new ArbitrationNotFoundException(id));
    }
}
