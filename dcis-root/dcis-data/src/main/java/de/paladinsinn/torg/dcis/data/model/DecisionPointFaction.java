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

/**
 * One faction of a decision point with the XP of its latest rating (ADR-062); equality uses the faction only, because a
 * decision point names each faction once.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class DecisionPointFaction {
    @Column(name = "faction_slug", length = 128, nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private String faction;

    /** The XP of the latest rating; {@code null} while unrated. */
    @Column(name = "xp")
    @ToString.Include
    private Integer xp;

    /** The balance of the faction after the booking of the latest rating; {@code null} while unrated. */
    @Column(name = "balance_after")
    private Integer balanceAfter;
}
