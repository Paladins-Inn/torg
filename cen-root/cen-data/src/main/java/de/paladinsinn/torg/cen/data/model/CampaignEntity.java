/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;

/**
 * JPA entity of the copy of the campaign (ADR-065). The version is that of the DCIS, not one for optimistic locking: the
 * repository writes the row with one statement that compares it.
 */
@Entity
@Table(name = "cen_campaign")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class CampaignEntity {
    @Id
    @Column(name = "slug", length = 128, nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private String slug;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "ced", nullable = false)
    private LocalDate ced;
}
