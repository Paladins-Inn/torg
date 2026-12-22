/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.UUID;

/**
 * One operative of a report: the registration of the operative and, once the commander has written it, the debrief of
 * the operative (description and success). A report holds at most one entry per operative, so two entries are equal
 * when they name the same operative. The report that holds the entry is its owner.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "operative")
@ToString(of = {"operative", "status", "success"})
public final class OperativeReportDebrief {
    /** The id of the operative. */
    private final UUID operative;
    /** The status of the registration. */
    @Builder.Default
    private final ParticipationStatus status = ParticipationStatus.TENTATIVE;
    /** A short description of the performance of the operative; {@code null} until the commander writes it. */
    private final String description;
    /** The success level of the operative; {@code null} until the commander writes it. */
    private final ReportSuccess success;

    /**
     * @param operative the id of the operative.
     * @return a new, tentative registration of the operative without debrief.
     */
    public static OperativeReportDebrief tentative(final UUID operative) {
        return OperativeReportDebrief.builder().operative(operative).build();
    }

    /**
     * @param status the new status.
     * @return a copy of this entry with the status.
     */
    public OperativeReportDebrief withStatus(final ParticipationStatus status) {
        return toBuilder().status(status).build();
    }

    /**
     * @param description the description of the performance.
     * @param success     the success level.
     * @return a copy of this entry with the debrief.
     */
    public OperativeReportDebrief withDebrief(final String description, final ReportSuccess success) {
        return toBuilder().description(description).success(success).build();
    }
}
