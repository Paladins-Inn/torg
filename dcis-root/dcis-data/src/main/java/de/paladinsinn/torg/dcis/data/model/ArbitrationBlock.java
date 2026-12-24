/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

/**
 * JPA embeddable of an entry of the arbitration-blocklist: a pair of two users, stored in the order the domain gives
 * it. Equality uses the pair only.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class ArbitrationBlock {
    @Column(name = "first_profile_id", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID first;

    @Column(name = "second_profile_id", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID second;

    /** The user profile of the judge or admin who added the entry. */
    @Column(name = "added_by_profile_id")
    private UUID addedBy;
}
