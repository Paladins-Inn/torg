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

/**
 * JPA entity of an operative (Storm Knight); mapped to the domain model by the persistence adapter.
 */
@Entity
@Table(
        name = "dcis_operative",
        uniqueConstraints = @UniqueConstraint(name = "dcis_operative_namespace_name_uk", columnNames = {"namespace", "name"}),
        indexes = @Index(name = "dcis_operative_faction_idx", columnList = "faction_slug")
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

    @Column(name = "faction_slug", length = 128, nullable = false)
    private String factionSlug;

    @Column(name = "cosm_slug", length = 128, nullable = false)
    private String cosmSlug;

    @Column(name = "occupation", length = 100)
    private String occupation;

    @Column(name = "portrait_url", length = 500)
    private String portraitUrl;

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
