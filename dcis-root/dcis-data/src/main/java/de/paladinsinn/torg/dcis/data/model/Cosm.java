/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA entity of a cosm that the DCIS took over from the Torg Codex (ADR-043). It has no history and no change log, because
 * nobody changes it in the DCIS. Equality uses the id only.
 */
@Entity
@Table(name = "dcis_cosm")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class Cosm {
    /** The ID of the cosm in the Torg Codex. */
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "created", nullable = false, updatable = false)
    private OffsetDateTime created;

    @Column(name = "modified")
    private OffsetDateTime modified;

    /** A deleted cosm stays readable and cannot be chosen. */
    @Column(name = "deleted")
    private OffsetDateTime deleted;

    @Column(name = "slug", length = 63, nullable = false, updatable = false)
    @ToString.Include
    private String slug;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    /** The revision of the last event of the Torg Codex; {@code null} if there was none. */
    @Column(name = "codex_revision")
    private Long codexRevision;

    @PrePersist
    void prePersist() {
        created = OffsetDateTime.now(Clock.systemUTC());
        modified = created;
    }

    @PreUpdate
    void preUpdate() {
        modified = OffsetDateTime.now(Clock.systemUTC());
    }
}
