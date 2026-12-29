/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.domain.model.FactionFieldSource;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of a faction (tenant, ADR-043); mapped to the domain model by the persistence adapter. Equality uses the
 * id only ({@link DcisEntity}).
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(
        name = "dcis_faction",
        uniqueConstraints = @UniqueConstraint(name = "dcis_faction_slug_uk", columnNames = "slug")
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Faction extends DcisEntity {
    @Column(name = "slug", length = 63, nullable = false, updatable = false)
    @ToString.Include
    private String slug;

    @Column(name = "name", length = 100, nullable = false)
    @ToString.Include
    private String name;

    @Column(name = "cosm", length = 63, nullable = false)
    @ToString.Include
    private String cosm;

    @NotAudited
    @Column(name = "cosm_id", nullable = false)
    private UUID cosmId;

    @Column(name = "system_name", length = 100)
    private String systemName;

    @Column(name = "description", length = 5000)
    private String description;

    /** The revision of the last event of the Torg Codex; {@code null} if there was none. */
    @NotAudited
    @Column(name = "codex_revision")
    private Long codexRevision;

    /** The Torg Codex deleted the faction while it had active operatives (ADR-043). */
    @Column(name = "withdrawn")
    private OffsetDateTime withdrawn;

    /** Where the cosm comes from (ADR-043). */
    @NotAudited
    @Enumerated(EnumType.STRING)
    @Column(name = "cosm_source", length = 16, nullable = false)
    private FactionFieldSource cosmSource = FactionFieldSource.DCIS;

    /** Where the system name comes from (ADR-043). */
    @NotAudited
    @Enumerated(EnumType.STRING)
    @Column(name = "system_name_source", length = 16, nullable = false)
    private FactionFieldSource systemNameSource = FactionFieldSource.DCIS;

    /** Where the description comes from (ADR-043). */
    @NotAudited
    @Enumerated(EnumType.STRING)
    @Column(name = "description_source", length = 16, nullable = false)
    private FactionFieldSource descriptionSource = FactionFieldSource.DCIS;

    // The images of the faction (ADR-042, ADR-043); an embedded value whose columns are all NULL is no image.
    /** The logo. */
    @Embedded
    @AttributeOverride(name = "imageId", column = @Column(name = "logo_image_id"))
    @AttributeOverride(name = "sourceUrl", column = @Column(name = "logo_source_url", length = 2000))
    @AttributeOverride(name = "alt", column = @Column(name = "logo_alt", length = 250))
    private FactionImageColumns logo;

    /** The favicon. */
    @Embedded
    @AttributeOverride(name = "imageId", column = @Column(name = "favicon_image_id"))
    @AttributeOverride(name = "sourceUrl", column = @Column(name = "favicon_source_url", length = 2000))
    @AttributeOverride(name = "alt", column = @Column(name = "favicon_alt", length = 250))
    private FactionImageColumns favicon;

    /** The symbol image. */
    @Embedded
    @AttributeOverride(name = "imageId", column = @Column(name = "symbol_image_id"))
    @AttributeOverride(name = "sourceUrl", column = @Column(name = "symbol_source_url", length = 2000))
    @AttributeOverride(name = "alt", column = @Column(name = "symbol_alt", length = 250))
    private FactionImageColumns symbol;

    /**
     * The history (audit log) of the faction (ADR-053). Read-only and never loaded with the faction: pages read the
     * history in a query of their own, and the history service writes the entries.
     */
    @NotAudited
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'FACTION'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
