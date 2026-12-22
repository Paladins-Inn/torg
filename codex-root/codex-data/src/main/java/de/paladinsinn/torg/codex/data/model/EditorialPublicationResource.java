/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Provisioned resource reference. No credentials, role assignments or permissions are stored. */
@Entity
@Table(name = "torg_editorial_publication_resource")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EditorialPublicationResource {
    @Id
    @Column(name = "publication_id")
    private UUID publicationId;
    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "publication_id")
    private Publication publication;
    @Column(name = "resource_id", unique = true, nullable = false)
    private String resourceId;

    // Explicit constructor: it sets only some columns; Lombok cannot generate a constructor for a subset of JPA fields.
    public EditorialPublicationResource(Publication publication, String resourceId) {
        this.publication = publication;
        this.resourceId = resourceId;
    }
}
