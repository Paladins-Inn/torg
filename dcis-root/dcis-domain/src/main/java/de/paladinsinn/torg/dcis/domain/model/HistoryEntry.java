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
import java.util.UUID;

/**
 * One entry of the history (audit log) of a DCIS data object (ADR-053). Entries are immutable: {@code modified}
 * always equals {@code created}. The only exception is the pseudonymization of the data object, which the persistence
 * applies to the stored entries of the former owner; the domain model never changes an entry. Not to be confused with
 * {@link OperativeHistoryEntry}, the link of an operative to a mission.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "ownerType", "ownerId", "creator", "type", "created"})
public final class HistoryEntry {
    /** The longest text of an entry. */
    public static final int MAX_DATA_LENGTH = 5000;
    /**
     * The text of the entries of a former owner after the pseudonymization of their data object (ADR-053). Stored in
     * English like every text of an entry, which is never translated later.
     */
    public static final String PSEUDONYMIZED_DATA = "Removed by pseudonymization";

    @Builder.Default
    private final UUID id = UUID.randomUUID();
    /** The kind of the data object the entry belongs to. */
    private final HistoryOwnerType ownerType;
    /** The id of the data object the entry belongs to. */
    private final UUID ownerId;
    /** The name of the user who wrote the entry. */
    private final String creator;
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
     * Creates a new entry.
     *
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param creator   the name of the user who writes the entry.
     * @param type      the type of the entry.
     * @param data      the text of the entry.
     * @param clock     the clock to read the creation time from.
     * @return the new entry with a fresh id.
     */
    public static HistoryEntry of(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final String creator,
            final HistoryType type,
            final String data,
            final Clock clock) {
        return HistoryEntry.builder()
                .ownerType(ownerType)
                .ownerId(ownerId)
                .creator(creator)
                .type(type)
                .data(data)
                .created(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @return the time of the last change: the creation time, unless the pseudonymization of the data object rewrote
     *         the entry (ADR-053).
     */
    public OffsetDateTime getModified() {
        return modified != null ? modified : created;
    }
}
