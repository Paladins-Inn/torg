/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpWriteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The MCP tools of the notes to operatives (ADR-070), like the pages below {@code /notes}: a signed-in caller sees the
 * notes the use case shows, the internal note only as a manager ({@code ORGA}, {@code JUDGE}, {@code ADMIN});
 * {@code ORGA} and {@code ADMIN} write the notes.
 */
@Component
@RequiredArgsConstructor
public class NoteMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.notes.enabled}. */
    public static final String GROUP = "notes";

    private final NoteToOperativesQuery query;
    private final NoteToOperativesCommand command;
    private final DcisMcpMapper mapper;
    private final DcisMcpSupport support;

    /**
     * @param faction        the faction; {@code null} for the default faction.
     * @param text           text searched in the name.
     * @param includeDeleted whether deleted notes are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of notes that the caller may see.
     */
    @McpTool(name = "notes_search", description = "Searches the notes to operatives of a faction that the caller may "
            + "see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public McpPage<NoteMcpDto> notesSearch(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "Text searched in the name.", required = false) final String text,
            @McpToolParam(description = "Whether deleted notes are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        OperativeCaller caller = support.caller();
        boolean internal = NoteToOperativesVisibility.seesAll(caller);
        return mapper.toPage(query.search(support.getFactions().resolve(faction),
                new NoteToOperativesFilter(DcisMcpSupport.text(text), DcisMcpSupport.flag(includeDeleted)),
                DcisMcpSupport.page(page, size), caller), note -> mapper.toNote(note, internal));
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the caller.
     * @param includeDeleted whether a deleted note is shown.
     * @return the note.
     */
    @McpTool(name = "note_get", description = "Shows a note to operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, group = GROUP)
    public NoteMcpDto noteGet(
            @McpToolParam(description = "The id of the note.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "Whether a deleted note is shown.", required = false)
            final Boolean includeDeleted) {
        OperativeCaller caller = support.caller();
        return mapper.toNote(require(id, faction, DcisMcpSupport.flag(includeDeleted), caller),
                NoteToOperativesVisibility.seesAll(caller));
    }

    /**
     * @param faction the faction of the new note.
     * @param note    the fields of the new note.
     * @return the created note.
     */
    @McpTool(name = "note_create", description = "Creates a note to operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public NoteMcpDto noteCreate(
            @McpToolParam(description = "The faction slug; the default faction if empty.", required = false)
            final String faction,
            @McpToolParam(description = "The fields of the new note.") final NoteMcpWriteDto note) {
        NoteToOperatives draft = mapper.note(note, query.newNote(support.getFactions().resolve(faction)),
                support.getContextPath());
        return mapper.toNote(command.create(draft, note.historyEntry(), support.caller()), true);
    }

    /**
     * @param id      the id of the note.
     * @param faction the faction named by the caller.
     * @param note    the new fields.
     * @return the changed note.
     */
    @McpTool(name = "note_update", description = "Changes a note to operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public NoteMcpDto noteUpdate(
            @McpToolParam(description = "The id of the note.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The new fields.") final NoteMcpWriteDto note) {
        OperativeCaller caller = support.caller();
        NoteToOperatives stored = require(id, faction, false, caller);
        return mapper.toNote(command.update(faction, id, mapper.note(note, stored, support.getContextPath()), null,
                note.historyEntry(), caller), true);
    }

    /**
     * @param id       the id of the note.
     * @param faction  the faction named by the caller.
     * @param factions the slugs of the factions of the note.
     * @return the changed note.
     */
    @McpTool(name = "note_assign_factions", description = "Sets the factions of a note to operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public NoteMcpDto noteAssignFactions(
            @McpToolParam(description = "The id of the note.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The slugs of the factions.") final List<String> factions) {
        return mapper.toNote(command.assignFactions(faction, id,
                new LinkedHashSet<>(Objects.requireNonNullElse(factions, List.of())), support.caller()), true);
    }

    /**
     * @param id      the id of the note.
     * @param faction the faction named by the caller.
     * @param confirm the id of the note again.
     * @return the id of the deleted note.
     */
    @McpTool(name = "note_delete", description = "Deletes a note to operatives; note_restore brings it back. Needs "
            + "confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, confirm = "id", group = GROUP)
    public String noteDelete(
            @McpToolParam(description = "The id of the note.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction,
            @McpToolParam(description = "The exact id, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(faction, id, support.caller());
        return id.toString();
    }

    /**
     * @param id      the id of the note.
     * @param faction the faction named by the caller.
     * @return the restored note.
     */
    @McpTool(name = "note_restore", description = "Restores a deleted note to operatives.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public NoteMcpDto noteRestore(
            @McpToolParam(description = "The id of the note.") final UUID id,
            @McpToolParam(description = "The faction slug, if known.", required = false) final String faction) {
        return mapper.toNote(command.restore(faction, id, support.caller()), true);
    }

    private NoteToOperatives require(final UUID id, final String faction, final boolean includeDeleted,
                                     final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, includeDeleted, caller)
                .orElseThrow(() -> new NoteToOperativesNotFoundException(faction, id));
    }
}
