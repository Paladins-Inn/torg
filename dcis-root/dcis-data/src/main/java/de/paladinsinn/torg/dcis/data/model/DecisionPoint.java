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
import java.util.UUID;

/**
 * JPA entity of a decision point of the campaign (ADR-062); mapped to the domain model by the persistence adapter.
 * Equality uses the id only ({@link DcisEntity}).
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_decision_point")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class DecisionPoint extends DcisEntity {
    @Column(name = "name", length = 100, nullable = false)
    @ToString.Include
    private String name;

    @Column(name = "short_description", length = 500, nullable = false)
    private String shortDescription;

    /** The world history of the decision point. */
    @Column(name = "long_text", length = 20000)
    private String longText;

    /** The ID of an image of the shared image function (ADR-042). */
    @Column(name = "image_id")
    private UUID image;

    @Column(name = "earliest_start", nullable = false)
    private OffsetDateTime earliestStart;

    @Column(name = "target", nullable = false)
    @ToString.Include
    private OffsetDateTime target;

    /** The time of the latest rating; {@code null} while unrated. */
    @Column(name = "rated")
    private OffsetDateTime rated;

    /** The factions of the decision point with the XP of its latest rating. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_decision_point_faction", joinColumns = @JoinColumn(name = "decision_point_id"))
    private Set<DecisionPointFaction> factions = new LinkedHashSet<>();

    /** The Core Earth Date (CED), a day of the game world without a time zone (ADR-062). */
    @Column(name = "ced")
    private LocalDate ced;

    /**
     * The history (audit log) of the decision point (ADR-053). Read-only and never loaded with the decision point:
     * pages read the history in a query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'DECISION_POINT'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
