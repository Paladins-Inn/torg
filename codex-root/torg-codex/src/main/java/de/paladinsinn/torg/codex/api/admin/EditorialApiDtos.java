/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Wire representations of the editorial admin API ({@code codex-root/torg-codex/src/test/resources/contracts/
 * admin-catalog.openapi.yaml}). They are never used on reader routes.
 */
public final class EditorialApiDtos {
    private EditorialApiDtos() {
    }

    /**
     * Search hit, choice or record identity.
     * @param area catalog area
     * @param id record UUID
     * @param name display name
     * @param markupKey server-issued key of an authorized choice, omitted otherwise
     */
    public record Result(String area, UUID id, String name,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String markupKey) {
    }

    /**
     * Authorized search results.
     * @param items results of the page
     * @param nextOffset offset of the next page, omitted at the end
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Results(List<Result> items, Integer nextOffset) {
    }

    /**
     * Authorized record with complete Markdown source.
     * @param record identity
     * @param values typed values keyed by field descriptor
     */
    public record Record(Result record, Map<String, Object> values) {
    }

    /**
     * Field descriptor.
     * @param key value key
     * @param label label
     * @param kind value kind
     * @param required whether required
     * @param mutable whether the caller may change it
     * @param repeated whether a list
     * @param choices enum choices
     * @param children nested descriptors
     * @param targetArea referenced area
     * @param relationship whether the field changes only through relationship deltas
     */
    public record Field(String key, String label, String kind, boolean required, boolean mutable, boolean repeated,
                 @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> choices,
                 @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Field> children,
                 @JsonInclude(JsonInclude.Include.NON_NULL) String targetArea, boolean relationship) {
    }

    /**
     * A revision of a record (ADR-066). Its number is a technical key, so it shows only within the path of its changes.
     * @param kind {@code created}, {@code changed}, or {@code removed}
     * @param created when it happened, UTC
     * @param author user profile that acted, omitted for a job and for a profile that the caller may not see
     * @param changes path of the changed values, omitted if the caller may not read them
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Revision(String kind, String created, UUID author, String changes) {
    }

    /**
     * A page of the revisions of a record.
     * @param content revisions, the newest first
     * @param page zero based page
     * @param size size of a page
     * @param totalElements number of all revisions
     * @param totalPages number of pages
     */
    public record RevisionPage(List<Revision> content, int page, int size, long totalElements, long totalPages) {
    }

    /**
     * The values before and after a revision.
     * @param kind {@code created}, {@code changed}, or {@code removed}
     * @param previousKnown whether the values before are known
     * @param changes changed fields, in the order of the form
     */
    public record Changes(String kind, boolean previousKnown, List<Change> changes) {
    }

    /**
     * A changed field with values in the form of {@link Record}.
     * @param field key of the field descriptor
     * @param label label of the field descriptor
     * @param before value before, omitted when empty or not known
     * @param after value after, omitted when empty
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Change(String field, String label, Object before, Object after) {
    }

    /**
     * Safe field diagnostic.
     * @param field field key
     * @param code reason
     * @param message explanation
     */
    public record Issue(String field, String code, String message) {
    }

    /**
     * Machine-readable error without protected source or credentials.
     * @param code reason
     * @param message explanation
     * @param issues field diagnostics, omitted when empty
     */
    public record Problem(String code, String message, @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Issue> issues) {
    }

    /**
     * Accepted draft.
     * @param valid always {@code true}
     */
    public record Valid(boolean valid) {
    }
}
