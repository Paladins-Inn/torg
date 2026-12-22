/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

/**
 * JPA embeddable of the debrief of one operative of a debrief. A debrief holds one entry per operative, so equality
 * uses the operative only.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class OperativeDebrief {
    @Column(name = "operative_id", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID operative;

    @Column(name = "description", length = 5000, nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "success", length = 16, nullable = false)
    @ToString.Include
    private de.paladinsinn.torg.dcis.domain.model.DebriefSuccess success;
}
