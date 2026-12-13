/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JPA entity of an operative (Storm Knight); mapped to the domain model by the persistence adapter.
 */
@Entity
@Table(
        name = "dcis_operative",
        uniqueConstraints = @UniqueConstraint(name = "dcis_operative_namespace_name_uk", columnNames = {"namespace", "name"})
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class Operative {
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

    @Column(name = "deleted")
    private OffsetDateTime deleted;

    @Column(name = "namespace", length = 100, nullable = false)
    @ToString.Include
    private String nameSpace;

    @Column(name = "name", length = 100, nullable = false)
    @ToString.Include
    private String name;

    @Column(name = "cosm_id", nullable = false)
    private UUID cosmId;

    @Column(name = "cosm_name", length = 100, nullable = false)
    private String cosmName;

    @Column(name = "xp", nullable = false)
    private long xp;

    @Column(name = "money", nullable = false)
    private long money;

    @Column(name = "description", length = 5000)
    private String description;

    @Column(name = "notes", length = 5000)
    private String notes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_operative_history", joinColumns = @JoinColumn(name = "operative_id"))
    @OrderBy("missionDate ASC")
    private List<OperativeHistoryEntry> history = new ArrayList<>();

    @PrePersist
    void prePersist() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (created == null) {
            created = now;
        }
        modified = now;
        history.forEach(entry -> entry.touch(now));
    }

    @PreUpdate
    void preUpdate() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        modified = now;
        history.forEach(entry -> entry.touch(now));
    }
}
