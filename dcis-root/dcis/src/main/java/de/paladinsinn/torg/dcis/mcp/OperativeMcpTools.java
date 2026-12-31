/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.HistoryChangesDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryEntryDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryPageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeDetailDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.HistoryApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryEntryNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeBriefing;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeReport;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The MCP tools of the operatives and their history (ADR-041, ADR-053, ADR-070), like the REST API at
 * {@code /api/operative}: everyone reads, a signed-in handler creates and changes the own operatives, and the use cases
 * decide who retires, reactivates, deletes, and reassigns an operative.
 */
@Component
@RequiredArgsConstructor
public class OperativeMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.operatives.enabled}. */
    public static final String GROUP = "operatives";

    private final OperativeQuery query;
    private final OperativeCommand command;
    private final OperativeOwnerCommand owners;
    private final HistoryQuery history;
    private final HistoryChangeQuery changes;
    private final BriefingQuery briefings;
    private final ReportQuery reports;
    private final OperativeApiMapper mapper;
    private final HistoryApiMapper historyMapper;
    private final DcisMcpSupport support;

    /**
     * @param faction        the faction; {@code null} for the default faction.
     * @param text           text searched in the name.
     * @param cosm           the cosm slug.
     * @param clearance      the clearance level.
     * @param includeDeleted whether retired operatives are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of operatives.
     */
    @McpTool(name = "operatives_search", description = "Searches the operatives of a faction by name, cosm, and "
            + "clearance level.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    @SuppressWarnings("java:S107") // a search takes its filter parameters
    public OperativePageDto operativesSearch(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "Text searched in the name.", required = false) final String text,
            @McpToolParam(description = "The cosm slug.", required = false) final String cosm,
            @McpToolParam(description = "The clearance level: alpha ... omega.", required = false)
            final String clearance,
            @McpToolParam(description = "Whether retired operatives are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        String tenant = support.getFactions().resolve(faction);
        ClearanceLevel level = DcisMcpSupport.text(clearance) == null ? null : ClearanceLevel.fromDb(clearance);
        Page<Operative> found = query.search(tenant, new OperativeFilter(DcisMcpSupport.text(text),
                DcisMcpSupport.text(cosm), level, DcisMcpSupport.flag(includeDeleted)), DcisMcpSupport.page(page, size));
        return mapper.toPage(found, support.api(support.caller()));
    }

    /**
     * @param id      the id of the operative.
     * @param faction the faction named by the caller; it must be the faction of the operative.
     * @return the operative.
     */
    @McpTool(name = "operative_get", description = "Shows an operative.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public OperativeDetailDto operativeGet(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        return mapper.toDetail(require(id, faction), support.api(support.caller()));
    }

    /**
     * @param faction   the faction of the new operative; it cannot be changed later.
     * @param operative the fields of the new operative.
     * @return the created operative.
     */
    @McpTool(name = "operative_create", description = "Registers a new operative of the caller in a faction.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public OperativeDetailDto operativeCreate(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The fields of the new operative.") final OperativeWriteDto operative) {
        String tenant = support.getFactions().resolve(faction);
        OperativeCaller caller = support.caller();
        Operative fresh = query.newOperative(tenant, caller.profileId());
        Operative saved = command.save(tenant, mapper.apply(operative, fresh, support.getContextPath()),
                operative.historyEntry(), caller);
        return mapper.toDetail(saved, support.api(caller));
    }

    /**
     * @param id        the id of the operative.
     * @param faction   the faction named by the caller.
     * @param operative the new fields.
     * @return the changed operative.
     */
    @McpTool(name = "operative_update", description = "Changes an operative.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public OperativeDetailDto operativeUpdate(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The new fields.") final OperativeWriteDto operative) {
        Operative stored = require(id, faction);
        OperativeCaller caller = support.caller();
        Operative saved = command.save(stored.getFaction(), mapper.apply(operative, stored, support.getContextPath()),
                operative.historyEntry(), caller);
        return mapper.toDetail(saved, support.api(caller));
    }

    /**
     * @param id      the id of the operative.
     * @param faction the faction named by the caller.
     * @return the retired operative.
     */
    @McpTool(name = "operative_retire", description = "Retires an operative; it can be reactivated.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public OperativeDetailDto operativeRetire(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        OperativeCaller caller = support.caller();
        return mapper.toDetail(command.retire(require(id, faction).getFaction(), id, caller), support.api(caller));
    }

    /**
     * @param id      the id of the operative.
     * @param faction the faction named by the caller.
     * @return the active operative.
     */
    @McpTool(name = "operative_reactivate", description = "Removes the retirement of an operative.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public OperativeDetailDto operativeReactivate(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        OperativeCaller caller = support.caller();
        return mapper.toDetail(command.reactivate(require(id, faction).getFaction(), id, caller),
                support.api(caller));
    }

    /**
     * @param id      the id of the operative.
     * @param faction the faction named by the caller.
     * @param confirm the id of the operative again.
     * @return the pseudonymized operative.
     */
    @McpTool(name = "operative_delete", description = "Deletes an operative: its name and data are pseudonymized "
            + "for good (ADR-041). Needs confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = GROUP)
    public OperativeDetailDto operativeDelete(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The exact id of the operative, to confirm the deletion.", required = false)
            final String confirm) {
        OperativeCaller caller = support.caller();
        return mapper.toDetail(command.pseudonymize(require(id, faction).getFaction(), id, caller),
                support.api(caller));
    }

    /**
     * @param id           the id of the operative.
     * @param faction      the faction named by the caller.
     * @param owner        the id of the user profile of the new owner.
     * @param historyEntry the text of the history entry.
     * @return the operative with its new owner.
     */
    @McpTool(name = "operative_assign_owner", description = "Assigns an operative to another user profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "JUDGE", "ADMIN"}, write = true, group = GROUP)
    public OperativeDetailDto operativeAssignOwner(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The id of the user profile of the new owner.") final UUID owner,
            @McpToolParam(description = "The text of the history entry.", required = false) final String historyEntry) {
        OperativeCaller caller = support.caller();
        return mapper.toDetail(owners.assignOwner(require(id, faction).getFaction(), id, owner, historyEntry, caller),
                support.api(caller));
    }

    /**
     * @param id             the id of the operative.
     * @param faction        the faction named by the caller.
     * @param type           the type of the entries: public, private, or secret.
     * @param includeDeleted whether deleted entries are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of history entries that the caller may see.
     */
    @McpTool(name = "operative_history", description = "Lists the history entries of an operative that the caller "
            + "may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    @SuppressWarnings("java:S107") // a list takes its filter parameters
    public HistoryPageDto operativeHistory(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The type: public, private, or secret.", required = false) final String type,
            @McpToolParam(description = "Whether deleted entries are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return historyMapper.toPage(history.history(HistoryOwner.of(require(id, faction)), historyMapper.toType(type),
                DcisMcpSupport.flag(includeDeleted), DcisMcpSupport.page(page, size), support.caller()));
    }

    /**
     * @param id      the id of the operative.
     * @param entry   the id of the history entry.
     * @param faction the faction named by the caller.
     * @return the changed values of the entry (ADR-066).
     */
    @McpTool(name = "operative_history_changes", description = "Shows the changed values of a history entry of an "
            + "operative.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public HistoryChangesDto operativeHistoryChanges(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The id of the history entry.") final UUID entry,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        return historyMapper.toChangesDto(changes.changes(HistoryOwner.of(require(id, faction)), entry,
                support.caller()).orElseThrow(() -> new HistoryEntryNotFoundException(entry)));
    }

    /**
     * @param id      the id of the operative.
     * @param faction the faction named by the caller.
     * @param type    the type of the entry: public, private, or secret.
     * @param data    the text of the entry.
     * @return the new entry.
     */
    @McpTool(name = "operative_history_add", description = "Adds a manual history entry to an operative.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, group = GROUP)
    public HistoryEntryDto operativeHistoryAdd(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The type: public, private, or secret.", required = false) final String type,
            @McpToolParam(description = "The text of the entry.") final String data) {
        return historyMapper.toDto(command.addHistory(require(id, faction), historyMapper.toType(type), data,
                support.caller()));
    }

    /**
     * @param id             the id of the operative.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether deleted briefings are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return the briefings of the operative that the caller may see.
     */
    @McpTool(name = "operative_briefings", description = "Lists the briefings of an operative with its status and "
            + "the personal rating the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public Page<OperativeBriefing> operativeBriefings(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether deleted briefings are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return briefings.briefingsOfOperative(id, faction, DcisMcpSupport.flag(includeDeleted),
                DcisMcpSupport.page(page, size), support.caller());
    }

    /**
     * @param id             the id of the operative.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether deleted reports are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return the reports of the operative that the caller may see.
     */
    @McpTool(name = "operative_reports", description = "Lists the reports of an operative with its status and the "
            + "personal rating the caller may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public Page<OperativeReport> operativeReports(
            @McpToolParam(description = "The id of the operative.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether deleted reports are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return reports.reportsOfOperative(id, faction, DcisMcpSupport.flag(includeDeleted),
                DcisMcpSupport.page(page, size), support.caller());
    }

    private Operative require(final UUID id, final String faction) {
        return query.findByIdForRequest(id, faction).orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }
}
