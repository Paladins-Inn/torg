/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.*;
import lombok.*;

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
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Operative extends DcisEntity {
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

    @Override
    protected void touched(final OffsetDateTime now) {
        history.forEach(entry -> entry.touch(now));
    }
}
