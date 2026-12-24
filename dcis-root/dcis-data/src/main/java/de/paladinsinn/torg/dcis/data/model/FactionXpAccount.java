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
 * JPA entity of the XP account of a faction (ADR-062): the id is the id of the faction, and the account has a version
 * of its own, apart from the faction. Equality uses the id only.
 */
@Entity
@Table(name = "dcis_faction_xp")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class FactionXpAccount {
    @Id
    @Column(name = "faction_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID faction;

    @Version
    @Column(name = "version", nullable = false)
    @ToString.Include
    private Integer version;

    @Column(name = "created", nullable = false, updatable = false)
    private OffsetDateTime created;

    @Column(name = "modified")
    private OffsetDateTime modified;

    @Column(name = "balance", nullable = false)
    @ToString.Include
    private int balance;

    @PrePersist
    void prePersist() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        if (created == null) {
            created = now;
        }
        modified = now;
    }

    @PreUpdate
    void preUpdate() {
        modified = OffsetDateTime.now(Clock.systemUTC());
    }
}
