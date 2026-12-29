/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port for explicit editorial saves. One call is one transaction: compare-and-advance of the record
 * revision (or the insert of a new record), the field changes, the stable slug seed, the collection relationship
 * changes with the compare-and-advance of every touched related record and the metadata-only audit entries commit
 * together or not at all.
 */
public interface EditorialCatalogWritePort {

    /**
     * Already authorized and validated membership delta of one relationship field. Members are identified by UUID;
     * members that are not named stay untouched.
     * @param add members to add, in submission order; list members are appended
     * @param remove members to remove
     */
    record Membership(List<UUID> add, Set<UUID> remove) {
        public Membership {
            add = List.copyOf(new ArrayList<>(new LinkedHashSet<>(add)));
            remove = Collections.unmodifiableSet(new LinkedHashSet<>(remove));
        }
    }

    /**
     * Expected revision of a related record the save changes, such as a moved perk or its previous group.
     * @param area the related record's area
     * @param id the related record's UUID
     * @param expectedRevision revision the validation was based on
     */
    record Guard(CatalogArea area, UUID id, long expectedRevision) {
    }

    /**
     * Already authorized and validated tag assignment of the saved entry (ADR-035): it replaces all of the entry's
     * tags. New tags are created as public root tags, or an existing tag of the same name (ignoring case) is reused.
     * @param assigned existing tags to assign
     * @param created names of tags to create and assign, in submission order
     */
    record Tagging(Set<UUID> assigned, List<String> created) {
        public Tagging {
            assigned = Collections.unmodifiableSet(new LinkedHashSet<>(assigned));
            created = List.copyOf(created);
        }
    }

    /**
     * Relationship changes of one save.
     * @param memberships deltas keyed by relationship field: {@code perks} of perk groups, {@code spells},
     *                    {@code miracles} or {@code powers} of lists and {@code unlockingPerks}
     * @param guards related records whose revisions are compared and advanced in the same transaction
     * @param tagging the entry's new tag assignment, or {@code null} to keep its tags
     */
    record Relations(Map<String, Membership> memberships, List<Guard> guards, Tagging tagging) {
        /** No relationship change. */
        public static final Relations NONE = new Relations(Map.of(), List.of());

        public Relations {
            memberships = Map.copyOf(memberships);
            guards = List.copyOf(guards);
        }

        // Explicit constructor: this record overload supplies no tagging as default.
        public Relations(Map<String, Membership> memberships, List<Guard> guards) {
            this(memberships, guards, null);
        }

        /** These changes with the entry's new tag assignment. */
        public Relations withTagging(Tagging changed) {
            return new Relations(memberships, guards, changed);
        }
    }

    /** The current revision, or empty when the record does not exist. Callers authorize before disclosing it. */
    OptionalLong revision(CatalogArea area, UUID id);

    /**
     * Replaces the editable state of an existing record, keeping its identity, and applies the relationship
     * deltas. Unnamed members, hidden ones included, and the products of members are never changed.
     *
     * @param area the record's catalog area
     * @param proposed the complete, already authorized and validated proposed state
     * @param expectedRevision revision the change was based on
     * @param relations authorized relationship deltas and related-record guards
     * @param actor local editor UUID for the audit entries
     * @return the new revision
     * @throws StaleRevisionException when {@code expectedRevision} is no longer current
     * @throws MissingRecordException when the record no longer exists
     * @throws RelatedConflictException when a guarded related record changed; nothing was written
     * @throws RejectedWriteException when the store rejects the values; nothing was written
     */
    long update(CatalogArea area, CatalogEntry proposed, long expectedRevision, Relations relations, UUID actor);

    /**
     * Inserts a new record with a generated UUID and revision {@code 0}, reserving a collision-free slug seed,
     * and applies the relationship additions. The identity of {@code proposed} is ignored.
     *
     * @param area the record's catalog area
     * @param proposed the complete, already authorized and validated new state
     * @param relations authorized relationship deltas and related-record guards
     * @param actor local editor UUID for the audit entries
     * @return the generated UUID
     * @throws ConflictException when a unique identifier is already taken
     * @throws RelatedConflictException when a guarded related record changed; nothing was written
     * @throws RejectedWriteException when the store rejects the values; nothing was written
     */
    UUID create(CatalogArea area, CatalogEntry proposed, Relations relations, UUID actor);

    /**
     * Deletes an existing record softly: the row and its unique identifiers stay, but no read finds the record any
     * more. The caller has authorized the deletion.
     *
     * @param area the record's catalog area; it must be deletable
     * @param id the record's UUID
     * @param expectedRevision revision the deletion is based on
     * @param actor local editor UUID for the audit entry
     * @return the new revision
     * @throws StaleRevisionException when {@code expectedRevision} is no longer current
     * @throws MissingRecordException when the record no longer exists
     * @throws RejectedWriteException when the store rejects the deletion; nothing was written
     */
    long delete(CatalogArea area, UUID id, long expectedRevision, UUID actor);

    /** A unique identifier of the change is already used by another record; nothing was written. */
    class ConflictException extends RuntimeException {
        private final String field;

        // Explicit constructor: it passes a fixed message to super(...) without a stack trace, which Lombok cannot express.
        public ConflictException(String field) {
            super("Editorial uniqueness conflict", null, false, false);
            this.field = field;
        }

        public String field() {
            return field;
        }
    }

    /** A related record touched by the save changed after validation; nothing was written. */
    class RelatedConflictException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public RelatedConflictException() {
            super("Related editorial record changed", null, false, false);
        }
    }

    /** The expected revision is no longer current. */
    class StaleRevisionException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public StaleRevisionException() {
            super("Stale editorial revision", null, false, false);
        }
    }

    /** The record no longer exists. */
    class MissingRecordException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public MissingRecordException() {
            super("Missing editorial record", null, false, false);
        }
    }

    /** The store rejected the values; the transaction was rolled back. */
    class RejectedWriteException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public RejectedWriteException() {
            super("Rejected editorial write", null, false, false);
        }
    }
}
