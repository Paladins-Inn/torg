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
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.envers.Audited;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

/** JPA entity of the campaign (ADR-062). Equality uses the id only. */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_campaign")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class Campaign extends DcisEntity {
    @Column(name = "slug", length = 63, nullable = false, updatable = false)
    @ToString.Include
    private String slug;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    @Column(name = "short_description", length = 500)
    private String shortDescription;

    /** The current Core Earth Date: a day without a time and a time zone. */
    @Column(name = "ced", nullable = false)
    @ToString.Include
    private LocalDate ced;

    /** The factions with their sides. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_campaign_faction", joinColumns = @JoinColumn(name = "campaign_id"))
    private Set<CampaignFaction> factions = new LinkedHashSet<>();
}
