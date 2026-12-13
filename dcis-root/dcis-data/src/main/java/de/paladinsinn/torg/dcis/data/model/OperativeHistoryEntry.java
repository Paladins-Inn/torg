/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.codex.domain.model.SuccessState;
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

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA embeddable of a single personnel file entry of an operative.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class OperativeHistoryEntry {
    @Column(name = "created", nullable = false)
    private OffsetDateTime created;

    @Column(name = "modified")
    private OffsetDateTime modified;

    @Column(name = "deleted")
    private OffsetDateTime deleted;

    @Column(name = "mission_uid", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID missionUid;

    @Column(name = "mission_name", length = 100, nullable = false)
    @ToString.Include
    private String missionName;

    @Column(name = "mission_date", nullable = false)
    private OffsetDateTime missionDate;

    @Column(name = "xp", nullable = false)
    private long xp;

    @Column(name = "payment", nullable = false)
    private long payment;

    @Enumerated(EnumType.STRING)
    @Column(name = "success", length = 32, nullable = false)
    private SuccessState success;

    @Column(name = "report", length = 5000)
    private String report;

    /**
     * Embeddables get no lifecycle callbacks; the owning operative maintains their timestamps.
     *
     * @param now the time of the change.
     */
    void touch(final OffsetDateTime now) {
        if (created == null) {
            created = now;
        }
        modified = now;
    }
}
