/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

/**
 * A member of the team of a debrief or report in a source copy (table {@code cen_source_team}, ADR-065). Equality uses
 * all fields, because the row has no id of its own.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
@ToString(onlyExplicitlyIncluded = true)
public class TeamMemberEmbeddable {
    /** The DCIS id of the operative. */
    @ToString.Include
    @Column(name = "operative_id", nullable = false)
    private UUID operative;

    /** The personal debrief, or {@code null}. */
    @Column(name = "description", length = 20000)
    private String description;

    /** The personal outcome, or {@code null}. */
    @Column(name = "outcome", length = 32)
    private String outcome;
}
