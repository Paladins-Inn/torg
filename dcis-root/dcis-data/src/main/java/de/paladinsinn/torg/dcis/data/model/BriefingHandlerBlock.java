/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA entity of a handler blocked from a briefing (ADR-056). The block lives outside the aggregate of the briefing, so
 * it has no version and changes neither the briefing nor its version. The pair of briefing and handler is the id, so
 * equality uses both. The block is not in the change log: the {@code private} history entries of the briefing record
 * each block and each lift (ADR-053, ADR-066).
 */
@Entity
@Table(name = "dcis_briefing_blocked_handler")
@IdClass(BriefingHandlerBlock.Key.class)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class BriefingHandlerBlock {
    /** The briefing. */
    @Id
    @Column(name = "briefing_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID briefing;

    /** The user profile of the blocked handler. */
    @Id
    @Column(name = "handler_profile_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID handler;

    /** The user profile that blocked the handler; {@code null} if unknown or purged. */
    @Column(name = "blocked_by_profile_id", updatable = false)
    private UUID blockedBy;

    /** The time of the block. */
    @Column(name = "created", nullable = false, updatable = false)
    private OffsetDateTime created;

    /**
     * The id of a block.
     *
     * @param briefing the briefing.
     * @param handler  the blocked handler.
     */
    public record Key(UUID briefing, UUID handler) implements Serializable {
    }
}
