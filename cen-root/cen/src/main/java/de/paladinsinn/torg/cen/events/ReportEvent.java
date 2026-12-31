/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The data of the events of a report (area {@code report}). The commander and the note are not read. Of the team, only
 * the confirmed members with their personal debriefs are read; the ingestion keeps only the members whose handlers
 * consent (ADR-041).
 */
@Getter
@Setter
public abstract class ReportEvent extends DcisObjectEvent {
    /** The name of the report. */
    private String name;
    /** The slug of the faction. */
    private String faction;
    /** The date of the game. */
    private OffsetDateTime date;
    /** The outcome: {@code FAILED}, {@code SUCCESS}, {@code GOOD}, or {@code OUTSTANDING}. */
    private String success;
    /** The title image, or {@code null}. */
    private String imageUrl;
    /** The Core Earth Date (CED), a day without a time zone, or {@code null}. */
    private LocalDate ced;
    /** The registrations with their personal debriefs. */
    private List<Member> team = new ArrayList<>();

    /**
     * A registration of an operative for the report with its personal debrief.
     */
    @Getter
    @Setter
    public static class Member {
        /** The operative. */
        private UUID operative;
        /** The status of the registration: {@code TENTATIVE}, {@code CONFIRMED}, or {@code DECLINED}. */
        private String status;
        /** The personal debrief, or {@code null}. */
        private String description;
        /** The personal outcome, or {@code null}. */
        private String success;

        /**
         * @return {@code true} if the operative took part.
         */
        public boolean isConfirmed() {
            return "CONFIRMED".equals(status);
        }
    }
}
