/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One entry of the history (audit log) of a DCIS data object (ADR-053). Entries are immutable: {@code modified}
 * always equals {@code created}. The only exception is the pseudonymization of the data object, which the persistence
 * applies to the stored entries of the former owner; the domain model never changes an entry.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "ownerType", "ownerId", "creator", "type", "created"})
public class HistoryEntry {
    /** The longest text of an entry. */
    public static final int MAX_DATA_LENGTH = 5000;
    /**
     * The text of the entries of a former owner after the pseudonymization of their data object (ADR-053). Stored in
     * English like every text of an entry, which is never translated later.
     */
    public static final String PSEUDONYMIZED_DATA = "Removed by pseudonymization";
    /**
     * The text of an entry whose creator typed a text of their own, after the deletion of their operative (ADR-041,
     * ADR-053). The creator, the type, and the time of the entry stay.
     */
    public static final String ERASED_DATA = "Removed at the deletion of the operative";

    @Builder.Default
    private final UUID id = UUID.randomUUID();
    /** The kind of the data object the entry belongs to. */
    private final HistoryOwnerType ownerType;
    /** The id of the data object the entry belongs to. */
    private final UUID ownerId;
    /**
     * The id of the user profile of the user who wrote the entry; {@code null} if the entry belongs to the
     * organisation, for example after a pseudonymization, or if the reader may not see the creator (ADR-053).
     */
    private final UUID creator;
    /**
     * The name of the user profile of the creator, for display only; filled when the entry is read and never stored
     * with the entry. {@code null} if the entry has no creator, the reader may not see it, or the name is unknown.
     */
    private final String creatorName;
    @Builder.Default
    private final HistoryType type = HistoryType.PUBLIC;
    /** The text of the entry: a default text in English, or the text the user wrote, as written. */
    private final String data;
    private final OffsetDateTime created;
    /** Equal to {@code created}, unless the pseudonymization of the data object rewrote the entry. */
    private final OffsetDateTime modified;
    /** Set when the entry has been deleted. */
    private final OffsetDateTime deleted;
    /**
     * Whether the entry is legal evidence (ADR-053): it was written in the transaction of its change, and no erasure of
     * personal data replaces its text.
     */
    private final boolean legal;
    /**
     * The revision of the change log that shows what the action changed (ADR-066); {@code null} if there is none, for
     * example for a manual entry.
     */
    private final Long revision;

    /**
     * Creates a new entry.
     *
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param creator   the id of the user profile of the user who writes the entry; {@code null} for the
     *                  organisation.
     * @param type      the type of the entry.
     * @param data      the text of the entry.
     * @param clock     the clock to read the creation time from.
     * @return the new entry with a fresh id.
     */
    public static HistoryEntry of(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final UUID creator,
            final HistoryType type,
            final String data,
            final Clock clock) {
        return of(ownerType, ownerId, creator, type, data, OffsetDateTime.now(clock));
    }

    /**
     * Creates a new entry of an event.
     *
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param creator   the id of the user profile that acted; {@code null} for the organisation.
     * @param type      the type of the entry.
     * @param data      the text of the entry.
     * @param created   the time of the event, never the later time of the writing.
     * @return the new entry with a fresh id.
     */
    public static HistoryEntry of(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final UUID creator,
            final HistoryType type,
            final String data,
            final OffsetDateTime created) {
        return HistoryEntry.builder()
                .ownerType(ownerType)
                .ownerId(ownerId)
                .creator(creator)
                .type(type)
                .data(data)
                .created(created)
                .build();
    }

    /**
     * Checks a text for an entry, for example the field {@code historyEntry} of a command (ADR-053). A use case MUST call
     * it before it changes anything: the entry is written after the commit, so a text that cannot be stored would cost
     * the trace of the action. Forbidden are control characters, apart from tabs and line breaks, and surrogates without
     * their partner.
     *
     * @param field the name of the field of the text.
     * @param text  the text of an entry, may be {@code null}.
     * @return the violations: the text is too long, or it has characters that cannot be stored; empty for a valid text.
     */
    public static List<Violation> violationsOf(final String field, final String text) {
        List<Violation> result = new ArrayList<>();
        if (text != null && text.strip().length() > MAX_DATA_LENGTH) {
            result.add(Violation.of(field, Violation.LENGTH, 1, MAX_DATA_LENGTH));
        }
        // A code point in the range of the surrogates is one without its partner.
        if (text != null && text.codePoints().anyMatch(HistoryEntry::isForbidden)) {
            result.add(Violation.of(field, Violation.CHARACTERS));
        }
        return List.copyOf(result);
    }

    private static boolean isForbidden(final int character) {
        return Character.getType(character) == Character.SURROGATE
                || Character.isISOControl(character) && "\t\n\r".indexOf(character) < 0;
    }

    /**
     * The creator is personal data (ADR-053): a reader who may not see it gets the entry without creator.
     *
     * @return a copy of this entry without creator and creator name.
     */
    public HistoryEntry withoutCreator() {
        return toBuilder().creator(null).creatorName(null).build();
    }

    /**
     * @return the time of the last change: the creation time, unless the pseudonymization of the data object rewrote
     *         the entry (ADR-053).
     */
    public OffsetDateTime getModified() {
        return modified != null ? modified : created;
    }
}
