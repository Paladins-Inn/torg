/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity of an event in the history of a user profile (ADR-064), table {@code torg_user_profile_history}. An event
 * is written once and never changed. Equality uses the id only.
 */
@Entity
@Table(name = "torg_user_profile_history")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class TorgUserProfileHistoryEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    /** The profile the event belongs to. */
    @Column(name = "user_profile_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID profileId;

    /** The profile that caused the event; {@code null} for the system or a purged profile. */
    @Column(name = "creator_profile_id", updatable = false)
    private UUID creatorProfileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = ColumnLengths.SHORT, nullable = false, updatable = false)
    @ToString.Include
    private ProfileHistoryType type;

    @Column(name = "data", length = ColumnLengths.HISTORY_DATA, updatable = false)
    private String data;

    @Column(name = "created", nullable = false, updatable = false)
    private Instant created;

    /** Who reads the event (ADR-053); stored by name. */
    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", length = ColumnLengths.VISIBILITY, nullable = false, updatable = false)
    private HistoryVisibility visibility;

    /** The revision of the change in the change log (ADR-066); {@code null} if there is none. */
    @Column(name = "revision", updatable = false)
    private Long revision;
}
