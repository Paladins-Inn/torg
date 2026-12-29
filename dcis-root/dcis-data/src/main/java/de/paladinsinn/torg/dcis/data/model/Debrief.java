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
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of a debrief with the debriefs of its operatives; mapped to the domain model by the persistence adapter.
 * Equality uses the id only ({@link DcisEntity}).
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_debrief")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Debrief extends DcisEntity {
    /** The id of the briefing. */
    @Column(name = "briefing_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID briefing;

    @Enumerated(EnumType.STRING)
    @Column(name = "success", length = 16, nullable = false)
    private de.paladinsinn.torg.dcis.domain.model.OutcomeLevel success;

    @Column(name = "description", length = 5000, nullable = false)
    private String description;

    /** The debriefs of the operatives. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_operative_debrief", joinColumns = @JoinColumn(name = "debrief_id"))
    private Set<OperativeDebrief> team = new LinkedHashSet<>();

    /** The Core Earth Date (CED), a day of the game world without a time zone (ADR-062). */
    @Column(name = "ced")
    private LocalDate ced;

    /**
     * The history (audit log) of the debrief (ADR-053). Read-only and never loaded with the debrief: pages read the history in a
     * query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'DEBRIEF'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
