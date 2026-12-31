/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.admin.EditorialApiDtos;
import de.paladinsinn.torg.codex.api.admin.EditorialApiMapper;
import de.paladinsinn.torg.codex.api.admin.EditorialAuthors;
import de.paladinsinn.torg.codex.api.security.CodexMcpCallers;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The editorial MCP tools (ADR-025, ADR-070). They follow the rules of the editorial admin API
 * {@code /api/admin/catalog}: a bearer token or a profile API key with the role {@code chief-editor} or an
 * {@code editors/<codex-id>}, never the DriveThruRPG key. The use cases keep their checks of the scope, so a record
 * outside the scope answers like a missing one. The tools return the Markdown source of the records, but render no
 * preview: the preview stays in the admin browser UI (ADR-025).
 */
public class CodexEditorialTools {
    /** The description of the argument {@code area} of the editorial tools. */
    static final String AREA = "The catalogue area as in the editorial admin API, for example spells, factions, or"
            + " perk-groups.";
    /** The default size of a page of revisions, as in the editorial admin API. */
    static final int DEFAULT_REVISIONS = 20;
    private static final String VALUES = "The values keyed by the field keys of editorial_fields.";
    private static final String RELATIONSHIPS = "The relationship changes keyed by field: {\"add\": [ids],"
            + " \"remove\": [ids]}.";

    private final EditorialCatalog catalog;
    private final EditorialHistoryQuery history;
    private final EditorialApiMapper mapper;
    private final EditorialAuthors authors;

    /**
     * @param catalog the editorial catalog.
     * @param history the change log of the records.
     * @param mapper  the mapper of the editorial admin API.
     * @param authors the authors of the changes that the editor may see.
     */
    public CodexEditorialTools(final EditorialCatalog catalog, final EditorialHistoryQuery history,
                               final EditorialApiMapper mapper, final EditorialAuthors authors) {
        this.catalog = catalog;
        this.history = history;
        this.mapper = mapper;
        this.authors = authors;
    }

    /**
     * @param area   the area.
     * @param query  the search text, or {@code null}.
     * @param offset the offset, or {@code null}.
     * @param limit  the size of the page, or {@code null}.
     * @return the records in the scope of the editor.
     */
    @McpTool(name = "editorial_search", description = "Searches the records of an area that the editor may edit.",
            annotations = @McpTool.McpAnnotations(title = "Search editable records", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public EditorialApiDtos.Results editorialSearch(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The search text.", required = false) final String query,
            @McpToolParam(description = "The offset of the page.", required = false) final Integer offset,
            @McpToolParam(description = "The size of the page, at most 100.", required = false) final Integer limit) {
        return mapper.toDto(catalog.search(area, query, Objects.requireNonNullElse(offset, 0),
                Objects.requireNonNullElse(limit, EditorialCatalog.DEFAULT_PAGE_SIZE)));
    }

    /**
     * @param area   the area.
     * @param record the record, or {@code null} for a new one.
     * @return the fields.
     */
    @McpTool(name = "editorial_fields", description = "Describes the fields of a record of an area, or of a new"
            + " record, with their kinds and whether the editor may change them.",
            annotations = @McpTool.McpAnnotations(title = "Fields of a record", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public List<EditorialApiDtos.Field> editorialFields(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The id of the record; absent for a new record.", required = false)
            final UUID record) {
        return mapper.toFieldDtos(catalog.fields(area, record));
    }

    /**
     * @param area the area.
     * @return the initial values of a new record.
     */
    @McpTool(name = "editorial_initial_values", description = "Gives the initial values of a new record of an area.",
            annotations = @McpTool.McpAnnotations(title = "Initial values", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public Map<String, Object> editorialInitialValues(@McpToolParam(description = AREA) final String area) {
        return catalog.initialValues(area);
    }

    /**
     * @param area the area.
     * @param id   the id.
     * @return the record with its Markdown source.
     */
    @McpTool(name = "editorial_read", description = "Reads a record with its complete Markdown source, if the editor"
            + " may edit it.",
            annotations = @McpTool.McpAnnotations(title = "Read a record", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public EditorialApiDtos.Record editorialRead(@McpToolParam(description = AREA) final String area,
                                                 @McpToolParam(description = "The id of the record.") final UUID id) {
        return mapper.toDto(catalog.read(area, id));
    }

    /**
     * @param area    the area.
     * @param purpose the purpose.
     * @param record  the record, or {@code null}.
     * @param field   the field, or {@code null}.
     * @param query   the search text, or {@code null}.
     * @param offset  the offset, or {@code null}.
     * @param limit   the size of the page, or {@code null}.
     * @return the choices.
     */
    @McpTool(name = "editorial_choices", description = "Lists the values that the editor may choose for a field:"
            + " purposes assignment, drm-marker, codex-link, or relationship.",
            annotations = @McpTool.McpAnnotations(title = "Choices of a field", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    @SuppressWarnings("java:S107") // the parameters of GET /api/admin/catalog/{area}/choices
    public EditorialApiDtos.Results editorialChoices(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The purpose: assignment, drm-marker, codex-link, or relationship.")
            final String purpose,
            @McpToolParam(description = "The id of the record.", required = false) final UUID record,
            @McpToolParam(description = "The key of the field.", required = false) final String field,
            @McpToolParam(description = "The search text.", required = false) final String query,
            @McpToolParam(description = "The offset of the page.", required = false) final Integer offset,
            @McpToolParam(description = "The size of the page, at most 100.", required = false) final Integer limit) {
        var choice = new EditorialCatalog.ChoiceQuery(purpose(purpose), record, field, query,
                Objects.requireNonNullElse(offset, 0),
                Objects.requireNonNullElse(limit, EditorialCatalog.DEFAULT_PAGE_SIZE));
        return mapper.toDto(catalog.choices(area, choice));
    }

    /**
     * @param area          the area.
     * @param record        the record, or {@code null} for a new one.
     * @param values        the values, or {@code null}.
     * @param relationships the relationship changes, or {@code null}.
     * @return whether the change is valid; an invalid change fails with its violations.
     */
    @McpTool(name = "editorial_validate", description = "Checks a change of a record, or a new record, without"
            + " saving or rendering it.",
            annotations = @McpTool.McpAnnotations(title = "Check a change", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public EditorialApiDtos.Valid editorialValidate(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The id of the record; absent for a new record.", required = false)
            final UUID record,
            @McpToolParam(description = VALUES, required = false) final Map<String, Object> values,
            @McpToolParam(description = RELATIONSHIPS, required = false) final Map<String, Object> relationships) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(EditorialApiMapper.RECORD, record == null ? null : record.toString());
        body.put(EditorialApiMapper.CHANGE_KEY, change(values, relationships));
        var draft = mapper.draft(body);
        catalog.validate(area, draft.record(), draft.change());
        return new EditorialApiDtos.Valid(true);
    }

    /**
     * @param area          the area.
     * @param values        the values.
     * @param relationships the relationship changes, or {@code null}.
     * @return the new record.
     */
    @McpTool(name = "editorial_create", description = "Creates a record of an area.",
            annotations = @McpTool.McpAnnotations(title = "Create a record", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL, write = true)
    public EditorialApiDtos.Record editorialCreate(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = VALUES) final Map<String, Object> values,
            @McpToolParam(description = RELATIONSHIPS, required = false) final Map<String, Object> relationships) {
        return mapper.toDto(catalog.create(area, mapper.change(change(values, relationships))));
    }

    /**
     * @param area          the area.
     * @param id            the id.
     * @param values        the changed values, or {@code null}.
     * @param relationships the relationship changes, or {@code null}.
     * @return the changed record.
     */
    @McpTool(name = "editorial_update", description = "Changes a record; the last save wins.",
            annotations = @McpTool.McpAnnotations(title = "Change a record", readOnlyHint = false,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL, write = true)
    public EditorialApiDtos.Record editorialUpdate(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The id of the record.") final UUID id,
            @McpToolParam(description = VALUES, required = false) final Map<String, Object> values,
            @McpToolParam(description = RELATIONSHIPS, required = false) final Map<String, Object> relationships) {
        return mapper.toDto(catalog.update(area, id, mapper.change(change(values, relationships))));
    }

    /**
     * @param area    the area; only factions can be deleted.
     * @param id      the id.
     * @param confirm the id again.
     * @return the confirmation.
     */
    @McpTool(name = "editorial_delete", description = "Deletes a faction (soft deletion). Repeat its id in confirm.",
            annotations = @McpTool.McpAnnotations(title = "Delete a faction", readOnlyHint = false,
                    destructiveHint = true, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL, write = true, confirm = "id")
    public CodexMcpResults.Done editorialDelete(
            @McpToolParam(description = "The area; only factions can be deleted.") final String area,
            @McpToolParam(description = "The id of the record.") final UUID id,
            @McpToolParam(description = "The id of the record again, to confirm the deletion.") final String confirm) {
        catalog.delete(area, id);
        return new CodexMcpResults.Done(id.toString(), "deleted");
    }

    /**
     * @param area the area.
     * @param id   the id.
     * @param page the page, or {@code null}.
     * @param size the size of the page, or {@code null}.
     * @return the revisions of the record.
     */
    @McpTool(name = "editorial_revisions", description = "Lists the revisions of a record with their authors, as far"
            + " as the editor may see them.",
            annotations = @McpTool.McpAnnotations(title = "Revisions of a record", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public EditorialApiDtos.RevisionPage editorialRevisions(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The id of the record.") final UUID id,
            @McpToolParam(description = "The page, from 0.", required = false) final Integer page,
            @McpToolParam(description = "The size of the page, at most 100.", required = false) final Integer size) {
        int number = Objects.requireNonNullElse(page, 0);
        int length = Objects.requireNonNullElse(size, DEFAULT_REVISIONS);
        var found = history.revisions(area, id, number, length);
        Authentication editor = SecurityContextHolder.getContext().getAuthentication();
        String path = "/api/admin/catalog/" + area + "/" + id + "/history";
        return new EditorialApiDtos.RevisionPage(found.content().stream().map(revision -> mapper.toDto(revision,
                authors.find(revision.actor(), editor).map(UserProfile::getId).orElse(null), path)).toList(),
                number, length, found.total(), Math.ceilDiv(found.total(), length));
    }

    /**
     * @param area     the area.
     * @param id       the id.
     * @param revision the revision.
     * @return the changes of the revision.
     */
    @McpTool(name = "editorial_changes", description = "Shows the changed fields of a revision of a record.",
            annotations = @McpTool.McpAnnotations(title = "Changes of a revision", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CodexMcpCallers.EDITORIAL)
    public EditorialApiDtos.Changes editorialChanges(
            @McpToolParam(description = AREA) final String area,
            @McpToolParam(description = "The id of the record.") final UUID id,
            @McpToolParam(description = "The number of the revision.") final long revision) {
        return mapper.toDto(history.changes(area, id, revision));
    }

    private static Map<String, Object> change(final Map<String, Object> values,
                                              final Map<String, Object> relationships) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (values != null) {
            body.put(EditorialApiMapper.VALUES, values);
        }
        if (relationships != null) {
            body.put(EditorialApiMapper.RELATIONSHIPS, relationships);
        }
        return body;
    }

    private static EditorialCatalog.Purpose purpose(final String purpose) {
        return Arrays.stream(EditorialCatalog.Purpose.values())
                .filter(candidate -> candidate.name().toLowerCase(Locale.ROOT).replace('_', '-').equals(purpose))
                .findFirst().orElseThrow(() -> EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(
                        "purpose", "choice", "Use assignment, drm-marker, codex-link or relationship."))));
    }
}
