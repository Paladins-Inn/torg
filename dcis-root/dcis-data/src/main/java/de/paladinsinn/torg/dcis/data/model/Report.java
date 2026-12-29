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
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.Formula;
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
 * JPA entity of a report with its operatives; mapped to the domain model by the persistence adapter. Equality uses the
 * id only ({@link DcisEntity}).
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_report")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Report extends DcisEntity {
    @Column(name = "name", length = 100, nullable = false)
    @ToString.Include
    private String name;

    /** The id of the user profile of the commander; {@code null} for the organisation (ADR-056). */
    @NotAudited
    @Column(name = "commander_profile_id", updatable = false)
    private UUID commander;

    /**
     * The name of the user profile of the commander, if it is active; read-only and never stored. The profile is
     * the shared profile of torg-security (ADR-056, ADR-064).
     */
    @NotAudited
    @Formula("(SELECT p.name FROM torg_user_profile p WHERE p.id = commander_profile_id AND p.closed_at IS NULL)")
    @Setter(AccessLevel.NONE)
    private String commanderName;

    @Column(name = "faction_slug", length = 128, nullable = false)
    @ToString.Include
    private String faction;

    /** The id of the note to operatives the report answers. */
    @Column(name = "note_id")
    private UUID note;

    @Column(name = "report_date", nullable = false)
    private OffsetDateTime date;

    @Enumerated(EnumType.STRING)
    @Column(name = "success", length = 16, nullable = false)
    private de.paladinsinn.torg.dcis.domain.model.OutcomeLevel success;

    /** The title image: an uploaded image ({@code /images/<uuid>}) or an external {@code https://} url (ADR-042). */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** The operatives with their registrations and debriefs. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_report_participant", joinColumns = @JoinColumn(name = "report_id"))
    private Set<ReportParticipant> team = new LinkedHashSet<>();

    /** The Core Earth Date (CED), a day of the game world without a time zone (ADR-062). */
    @Column(name = "ced")
    private LocalDate ced;

    /**
     * The history (audit log) of the report (ADR-053). Read-only and never loaded with the report: pages read the history in a
     * query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'REPORT'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
