/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of a source copy (ADR-065); only the publishable fields of the DCIS object. Equality uses the key only.
 */
@Entity
@Table(name = "cen_source")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class SourceEntity {
    @EmbeddedId
    @EqualsAndHashCode.Include
    @ToString.Include
    private SourceKey key;

    @Version
    @Column(name = "row_version", nullable = false)
    private Integer rowVersion;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "name", length = 500)
    private String name;

    @Column(name = "summary", length = 20000)
    private String summary;

    @Column(name = "long_text", length = 20000)
    private String longText;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cen_source_faction",
            joinColumns = {@JoinColumn(name = "kind", referencedColumnName = "kind"),
                @JoinColumn(name = "source_id", referencedColumnName = "source_id")})
    @Column(name = "faction_slug", length = 128, nullable = false)
    private Set<String> factions = new LinkedHashSet<>();

    @Column(name = "ced")
    private LocalDate ced;

    @Column(name = "ced_assigned", nullable = false)
    private boolean cedAssigned;

    @Column(name = "happened")
    private Instant happened;

    @Column(name = "image_url", length = 2000)
    private String imageUrl;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "outcome", length = 32)
    private String outcome;

    @Column(name = "xp")
    private Integer xp;

    @Column(name = "pseudonymized")
    private Boolean pseudonymized;

    @Column(name = "news_consent")
    private Boolean newsConsent;

    /** The version of the declaration of the consent of an operative; {@code null} otherwise. */
    @Column(name = "news_consent_declaration", length = 16)
    private String newsConsentDeclaration;

    /** The DCIS id of the parent: the briefing of a debrief or the mission of a briefing; {@code null} otherwise. */
    @Column(name = "parent_id")
    private UUID parentId;

    /** The members of the team of a debrief or report; only operatives with a consent (ADR-041). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cen_source_team",
            joinColumns = {@JoinColumn(name = "kind", referencedColumnName = "kind"),
                @JoinColumn(name = "source_id", referencedColumnName = "source_id")})
    private Set<TeamMemberEmbeddable> team = new LinkedHashSet<>();

    @Column(name = "dcis_published")
    private Boolean dcisPublished;

    @Column(name = "rated")
    private Instant rated;

    @Column(name = "source_created")
    private Instant created;

    @Column(name = "source_modified")
    private Instant modified;

    @Column(name = "source_deleted")
    private Instant deleted;

    @Column(name = "fingerprint", length = 64, nullable = false)
    private String fingerprint;

    @Column(name = "received", nullable = false)
    private Instant received;

    /** The time of the event that ended the consent for an operative; {@code null} otherwise. */
    @Column(name = "consent_ended")
    private Instant consentEnded;
}
