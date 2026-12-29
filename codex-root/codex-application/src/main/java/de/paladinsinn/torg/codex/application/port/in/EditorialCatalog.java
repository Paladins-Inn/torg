/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port of the editorial catalog shared by the admin browser and the admin API (ADR-025).
 *
 * <p>Every operation authorizes the stored record before it evaluates proposed changes; missing and
 * out-of-scope records are indistinguishable. Values are typed by the category's {@link Field} descriptors and
 * contain complete, uncensored source. Failures are reported as {@link EditorialCatalogException}.
 */
public interface EditorialCatalog {

    /** Maximum and default page sizes of editorial searches. */
    int MAX_PAGE_SIZE = 100;
    int DEFAULT_PAGE_SIZE = 25;

    /**
     * An authorized search hit or choice without source.
     * @param area canonical catalog area path segment
     * @param id stable record identity
     * @param name display name
     * @param markupKey server-issued key of an authorized choice, such as a publication Codex ID or a reference
     *                  slug; {@code null} for search hits
     */
    record Summary(String area, UUID id, String name, String markupKey) {
        // Explicit constructor: this record overload supplies no markup key as default.
        public Summary(String area, UUID id, String name) {
            this(area, id, name, null);
        }
    }

    /** Purposes of choice lookups. */
    enum Purpose {
        /** Publications the caller may assign to a record. */
        ASSIGNMENT,
        /** Publications the caller may name in a DRM marker. */
        DRM_MARKER,
        /** Targets of Codex links (guided insertion arrives with US5). */
        CODEX_LINK,
        /** Targets of a reference field. */
        RELATIONSHIP
    }

    /**
     * A choice lookup.
     * @param purpose what the choice is used for
     * @param record record being edited, or {@code null} for a creation
     * @param field reference field key, required for relationship lookups
     * @param query case-insensitive name filter, or {@code null}
     * @param offset first result
     * @param limit page size between 1 and {@link #MAX_PAGE_SIZE}
     */
    record ChoiceQuery(Purpose purpose, UUID record, String field, String query, int offset, int limit) { }

    /**
     * @param items authorized summaries sorted by name and UUID
     * @param nextOffset offset of the next page, or {@code null} at the end
     */
    record Page(List<Summary> items, Integer nextOffset) {
        public Page {
            items = List.copyOf(items);
        }
    }

    /** Value kinds of field descriptors. */
    enum Kind {
        TEXT, MARKDOWN, INTEGER, DECIMAL, BOOLEAN, ENUM, RECORD, REFERENCE,
        /** The address {@code /images/<uuid>} of an image of the shared image function (ADR-042). */
        IMAGE
    }

    /**
     * Describes one editable or informational field of a category.
     * @param key value key in {@link Record#values()} and {@link Change#values()}
     * @param label human-readable label
     * @param kind value kind
     * @param required whether a value is required
     * @param mutable whether the caller may submit a change
     * @param repeated whether the value is a list
     * @param choices allowed values of an enum field, otherwise empty
     * @param children nested fields of a record field, otherwise empty
     * @param targetArea area of referenced records, or {@code null}
     * @param relationship whether the field is a collection relationship: it is changed only through a
     *                     {@link RelationDelta} in {@link Change#relationships()}, and its value lists the current
     *                     members the caller may edit as {@code {id, name}} objects; hidden members are omitted
     */
    record Field(String key, String label, Kind kind, boolean required, boolean mutable, boolean repeated,
                 List<String> choices, List<Field> children, String targetArea, boolean relationship) {
        public Field {
            choices = List.copyOf(choices);
            children = List.copyOf(children);
        }
    }

    /**
     * An authorized record with complete source.
     * @param summary identity and name
     * @param revision opaque aggregate revision used for optimistic concurrency
     * @param values typed values keyed by field key
     */
    record Record(Summary summary, long revision, Map<String, Object> values) { }

    /**
     * Membership delta of a collection relationship; members that are not named stay untouched.
     * @param add member identities to add, in submission order
     * @param remove member identities to remove
     */
    record RelationDelta(Set<UUID> add, Set<UUID> remove) {
        public RelationDelta {
            add = add == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(add));
            remove = remove == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(remove));
        }
    }

    /**
     * A proposed change; omitted values stay unchanged.
     * @param values changed values keyed by field key; {@code null} values clear optional fields
     * @param relationships collection deltas keyed by field key
     */
    record Change(Map<String, Object> values, Map<String, RelationDelta> relationships) {
        public Change {
            values = values == null ? Map.of() : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(values));
            relationships = relationships == null ? Map.of() : Map.copyOf(relationships);
        }
    }

    /**
     * A field diagnostic that never contains protected source.
     * @param field affected field key
     * @param code machine-readable reason
     * @param message safe human-readable explanation
     */
    record Issue(String field, String code, String message) { }

    Page search(String area, String query, int offset, int limit);

    /** Field descriptors for updating {@code record}, or for creation when {@code record} is {@code null}. */
    List<Field> fields(String area, UUID record);

    /**
     * The values that a creation starts with, keyed by field key: a new faction belongs to the free tier and to the
     * default cosm. A creation that omits such a value gets it. Publications that the caller may not assign are left out.
     */
    Map<String, Object> initialValues(String area);

    Record read(String area, UUID id);

    /**
     * Creates a record from the change with a generated UUID and the initial revision, after the same scope, field
     * and markup checks as an update; returns the committed record.
     */
    Record create(String area, Change change);

    /** Authorized, paged choices for assignments, markers or reference fields; never contains source. */
    Page choices(String area, ChoiceQuery query);

    /** Saves the change if {@code expectedRevision} is still current; returns the committed record. */
    Record update(String area, UUID id, long expectedRevision, Change change);

    /**
     * Deletes a record softly if {@code expectedRevision} is still current: nobody reads it any more, and its unique
     * identifiers stay taken. The same scope as for an update applies. Only the categories with
     * {@link de.paladinsinn.torg.codex.domain.catalog.CatalogArea#isDeletable()} allow it; every other one is denied.
     */
    void delete(String area, UUID id, long expectedRevision);

    /** Validates a draft with the same scope and field rules as saving, without persisting or rendering it. */
    void validate(String area, UUID record, Change change);
}
