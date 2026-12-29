/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Common JPA base of all DCIS entities: identity, optimistic locking and the lifecycle timestamps.
 *
 * <p>The id is assigned on the first persist unless already set; {@code created} is kept once set, {@code modified}
 * follows every persist and update. Equality is restricted to the id; subclasses add their own {@code canEqual} via
 * {@code @EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)}.
 */
@MappedSuperclass
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public abstract class DcisEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "created", nullable = false, updatable = false)
    private OffsetDateTime created;

    @Column(name = "modified")
    private OffsetDateTime modified;

    @Audited(withModifiedFlag = true)
    @Column(name = "deleted")
    private OffsetDateTime deleted;

    @PrePersist
    protected void prePersist() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (created == null) {
            created = now;
        }
        modified = now;
        touched(now);
    }

    @PreUpdate
    protected void preUpdate() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        modified = now;
        touched(now);
    }

    /**
     * Hook called after the timestamps were set by {@link #prePersist()} or {@link #preUpdate()}, e.g. to maintain
     * the timestamps of embeddables, which get no lifecycle callbacks of their own.
     *
     * @param now the time of the change.
     */
    protected void touched(final OffsetDateTime now) {
        // nothing to do by default
    }
}
