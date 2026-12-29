/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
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

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of an arbitration (ADR-060); mapped to the domain model by the persistence adapter. Equality uses the id
 * only ({@link DcisEntity}). The display names of the judge, the starter, and the parties are never stored: the
 * adapter reads them from the user profiles.
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_arbitration")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Arbitration extends DcisEntity {
    @Column(name = "name", length = 100, nullable = false)
    @ToString.Include
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", length = 16, nullable = false)
    private ArbitrationSubjectType subjectType;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    /** The first user of the challenged blocklist entry; {@code null} for other subjects. */
    @Column(name = "subject_first_profile_id")
    private UUID subjectFirst;

    /** The second user of the challenged blocklist entry; {@code null} for other subjects. */
    @Column(name = "subject_second_profile_id")
    private UUID subjectSecond;

    @Column(name = "claim", length = 5000, nullable = false)
    private String claim;

    @Column(name = "judgment", length = 5000)
    private String judgment;

    @Column(name = "judge_profile_id")
    private UUID judge;

    @NotAudited
    @Column(name = "judge_assigned_at")
    private OffsetDateTime judgeAssignedAt;

    /** Empty after the purge of the user profile that started the arbitration (ADR-064). */
    @Column(name = "started_by_profile_id")
    private UUID startedBy;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_arbitration_party", joinColumns = @JoinColumn(name = "arbitration_id"))
    private Set<ArbitrationParty> parties = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_arbitration_block", joinColumns = @JoinColumn(name = "arbitration_id"))
    private Set<ArbitrationBlock> blocklist = new LinkedHashSet<>();

    /**
     * The history (audit log) of the arbitration (ADR-053). Read-only and never loaded with the arbitration: the
     * history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'ARBITRATION'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
