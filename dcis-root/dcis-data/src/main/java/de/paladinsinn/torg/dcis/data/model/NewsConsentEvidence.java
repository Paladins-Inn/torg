/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA entity of the evidence of a consent to the naming of an operative in Core Earth News (ADR-041). It references
 * neither the operative nor the user profile, because it outlives the profile.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Entity
@Table(name = "dcis_news_consent_evidence")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class NewsConsentEvidence {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Column(name = "operative_id", nullable = false, updatable = false)
    private UUID operative;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private UUID profile;

    @Column(name = "granted_at", nullable = false, updatable = false)
    private OffsetDateTime granted;

    @Column(name = "ended_at")
    private OffsetDateTime ended;

    @Column(name = "declaration", length = 32, nullable = false, updatable = false)
    private String declaration;

    @Column(name = "language", length = 8, nullable = false, updatable = false)
    private String language;

    @Column(name = "handler_name", length = 255, nullable = false, updatable = false)
    private String handlerName;

    /** Encrypted at rest (ADR-009). */
    @Convert(converter = ContactDataConverter.class)
    @Column(name = "handler_email", length = 1024, updatable = false)
    private String handlerEmail;

    @Column(name = "profile_deleted_at")
    private OffsetDateTime profileDeleted;

    @Column(name = "delete_after")
    private OffsetDateTime deleteAfter;

    @Column(name = "held_since")
    private OffsetDateTime heldSince;
}
