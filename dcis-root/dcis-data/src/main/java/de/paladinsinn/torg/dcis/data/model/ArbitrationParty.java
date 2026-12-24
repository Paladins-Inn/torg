/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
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
 * JPA embeddable of a party of an arbitration. An arbitration holds one entry per user profile, so equality uses the
 * profile only.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class ArbitrationParty {
    @Column(name = "profile_id", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID profile;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 16, nullable = false)
    @ToString.Include
    private ArbitrationPartyRole role;
}
