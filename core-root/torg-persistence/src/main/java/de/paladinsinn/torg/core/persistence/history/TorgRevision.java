/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity of a revision of the change log (ADR-066), table {@code torg_revision}: one transaction that changed at least
 * one audited object. The audit tables with the suffix {@code _aud} refer to it. The schema comes from the configuration, never
 * from the entity (ADR-047).
 */
@Entity
@Table(name = "torg_revision")
@RevisionEntity
@EntityListeners(RevisionActorListener.class)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class TorgRevision {
    @Id
    @RevisionNumberGenerator.Numbered
    @RevisionNumber
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    /** The time of the change. */
    @RevisionTimestamp
    @Column(name = "created", nullable = false, updatable = false)
    @ToString.Include
    private Instant created;

    /** The user profile that acted; {@code null} for a job, for an event, and after the purge of the profile. */
    @Column(name = "actor_profile_id")
    private UUID actorProfileId;
}
