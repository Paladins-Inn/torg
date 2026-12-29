/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of an operative (Storm Knight); mapped to the domain model by the persistence adapter.
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(
        name = "dcis_operative",
        uniqueConstraints = @UniqueConstraint(name = "dcis_operative_owner_name_uk", columnNames = {"owner_profile_id", "name"}),
        indexes = @Index(name = "dcis_operative_faction_idx", columnList = "faction_slug")
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Operative extends DcisEntity {
    /** The id of the user profile that owns the operative; {@code null} for the organisation (ADR-041, ADR-056). */
    @Column(name = "owner_profile_id")
    @ToString.Include
    private UUID owner;

    /** The time since which the owner owns the operative (ADR-041); {@code null} if it is unknown or nobody owns it. */
    @NotAudited
    @Column(name = "owner_since")
    private OffsetDateTime ownerSince;

    /**
     * The name of the owning user profile, if it is active; read-only and never stored. The profile is
     * the shared profile of torg-security (ADR-056, ADR-064).
     */
    @NotAudited
    @Formula("(SELECT p.name FROM torg_user_profile p WHERE p.id = owner_profile_id AND p.closed_at IS NULL)")
    @Setter(AccessLevel.NONE)
    private String ownerName;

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

    @NotAudited
    @Column(name = "money", nullable = false)
    private long money;

    @Column(name = "description", length = 5000)
    private String description;

    @Column(name = "notes", length = 5000)
    private String notes;

    /** The time of the consent to the naming in Core Earth News (ADR-041); {@code null} without a consent. */
    @Column(name = "news_consent_since")
    private OffsetDateTime newsConsentSince;

    /** The version of the declaration that the handler confirmed; {@code null} without a consent. */
    @Column(name = "news_consent_declaration", length = 32)
    private String newsConsentDeclaration;

    /**
     * The history (audit log) of the operative (ADR-053). Read-only and never loaded with the operative: pages read
     * the history in a query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'OPERATIVE'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();

}
