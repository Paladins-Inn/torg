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
 * JPA entity of a briefing with its team; mapped to the domain model by the persistence adapter. Equality uses the id
 * only ({@link DcisEntity}).
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_briefing")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Briefing extends DcisEntity {
    /** The id of the mission. */
    @Column(name = "mission_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID mission;

    @Column(name = "faction_slug", length = 128, nullable = false)
    @ToString.Include
    private String faction;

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

    @Column(name = "session_date", nullable = false)
    private OffsetDateTime date;

    /** The IANA time zone id in which the commander entered the date (ADR-044); UTC by default. */
    @Column(name = "time_zone", length = 64, nullable = false)
    private String timeZone = "UTC";

    @Column(name = "location", length = 200, nullable = false)
    private String location;

    /** The number of operatives the briefing seeks. */
    @Column(name = "max_operatives", nullable = false)
    private int maxOperatives;

    /** The places the commander reserves for operatives the commander adds personally. */
    @Column(name = "reserved_places", nullable = false)
    private int reservedPlaces;

    /** The registrations of the operatives. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_briefing_participant", joinColumns = @JoinColumn(name = "briefing_id"))
    private Set<BriefingParticipant> team = new LinkedHashSet<>();

    /** The Core Earth Date (CED), a day of the game world without a time zone (ADR-062). */
    @Column(name = "ced")
    private LocalDate ced;

    /**
     * The history (audit log) of the briefing (ADR-053). Read-only and never loaded with the briefing: pages read the history in a
     * query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'BRIEFING'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
