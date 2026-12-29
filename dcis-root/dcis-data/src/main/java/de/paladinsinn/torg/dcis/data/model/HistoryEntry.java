/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.Formula;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA entity of one history entry of a DCIS data object (ADR-053). The table holds the entries of all kinds of data
 * objects; {@code owner_type} and {@code owner_id} tie an entry to its object, without a foreign key. Entries are
 * immutable, so the entity has no version and no lifecycle callbacks: the domain sets the id and the timestamps.
 */
@Entity
@Table(
        name = "history_entry",
        indexes = @Index(name = "history_entry_owner_idx", columnList = "owner_type, owner_id, created")
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class HistoryEntry {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", length = 32, nullable = false, updatable = false)
    @ToString.Include
    private HistoryOwnerType ownerType;

    @Column(name = "owner_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID ownerId;

    /** The id of the user profile of the creator; {@code null} for the organisation (ADR-053, ADR-056). */
    @Column(name = "creator_profile_id", updatable = false)
    private UUID creator;

    /**
     * The name of the user profile of the creator, if it is active; read-only and never stored. The profile is
     * the shared profile of torg-security (ADR-056, ADR-064).
     */
    @Formula("(SELECT p.name FROM torg_user_profile p WHERE p.id = creator_profile_id AND p.closed_at IS NULL)")
    @Setter(AccessLevel.NONE)
    private String creatorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 16, nullable = false, updatable = false)
    @ToString.Include
    private HistoryType type;

    @Column(name = "data", length = 5000, nullable = false, updatable = false)
    private String data;

    @Column(name = "created", nullable = false, updatable = false)
    private OffsetDateTime created;

    @Column(name = "modified", nullable = false, updatable = false)
    private OffsetDateTime modified;

    @Column(name = "deleted")
    private OffsetDateTime deleted;

    /** Legal evidence, which no erasure of personal data replaces (ADR-053). */
    @Column(name = "legal", nullable = false, updatable = false)
    private boolean legal;

    /** The revision of the change in the change log (ADR-066); {@code null} if there is none. */
    @Column(name = "revision", updatable = false)
    private Long revision;
}
