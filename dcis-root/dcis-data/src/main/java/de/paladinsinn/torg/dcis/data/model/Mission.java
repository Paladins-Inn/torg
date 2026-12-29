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
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * JPA entity of a mission; mapped to the domain model by the persistence adapter. Equality uses the id only
 * ({@link DcisEntity}).
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_mission")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Mission extends DcisEntity {
    @Column(name = "name", length = 100, nullable = false)
    @ToString.Include
    private String name;

    @Column(name = "description", length = 5000, nullable = false)
    private String description;

    /** The slugs of the factions (tenants) the mission is assigned to. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_mission_faction", joinColumns = @JoinColumn(name = "mission_id"))
    @Column(name = "faction_slug", length = 128, nullable = false)
    private Set<String> factions = new LinkedHashSet<>();

    @Column(name = "start_date", nullable = false)
    private OffsetDateTime start;

    /** The ISO 8601 period, for example {@code P3M}. */
    @Column(name = "period", length = 32, nullable = false)
    private String period;

    @Column(name = "published", nullable = false)
    private boolean published;

    @Column(name = "drivethru_url", length = 500)
    private String driveThruUrl;

    @Column(name = "success_criteria", length = 5000, nullable = false)
    private String successCriteria;

    @Column(name = "good_success_criteria", length = 5000, nullable = false)
    private String goodSuccessCriteria;

    @Column(name = "outstanding_success_criteria", length = 5000, nullable = false)
    private String outstandingSuccessCriteria;

    /** The title image: an uploaded image ({@code /images/<uuid>}) or an external {@code https://} url (ADR-042). */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** The Core Earth Date (CED), a day of the game world without a time zone (ADR-062). */
    @Column(name = "ced")
    private LocalDate ced;

    /**
     * The history (audit log) of the mission (ADR-053). Read-only and never loaded with the mission: pages read the history in a
     * query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'MISSION'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
