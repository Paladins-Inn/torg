/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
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
 * JPA embeddable of an operative of a report: its registration and its debrief. A report holds one entry per
 * operative, so equality uses the operative only.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class ReportParticipant {
    @Column(name = "operative_id", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID operative;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 16, nullable = false)
    @ToString.Include
    private ParticipationStatus status;

    /** Whether the owner (handler) of the operative consented; {@code true} for rows without consent data. */
    @Column(name = "owner_consent", nullable = false)
    @ToString.Include
    private boolean ownerConsent = true;

    /** Whether the commander of the report consented. */
    @Column(name = "commander_consent", nullable = false)
    @ToString.Include
    private boolean commanderConsent;

    @Column(name = "description", length = 5000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "success", length = 16)
    private de.paladinsinn.torg.dcis.domain.model.ReportSuccess success;
}
