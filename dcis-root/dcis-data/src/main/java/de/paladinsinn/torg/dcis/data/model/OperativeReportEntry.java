/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.core.domain.rules.SuccessState;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA embeddable of a single report of the personnel file of an operative; the sibling of
 * {@link OperativeHistoryEntry}, the link to a mission.
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class OperativeReportEntry {
    @Column(name = "created", nullable = false)
    private OffsetDateTime created;

    @Column(name = "modified")
    private OffsetDateTime modified;

    @Column(name = "deleted")
    private OffsetDateTime deleted;

    @Column(name = "report_uid", nullable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID reportUid;

    @Column(name = "report_name", length = 100, nullable = false)
    @ToString.Include
    private String reportName;

    @Column(name = "report_date", nullable = false)
    private OffsetDateTime reportDate;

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
