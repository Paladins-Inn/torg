/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The data of the events of a debrief (area {@code debrief}, ADR-065): the briefing, the outcome, the description, and
 * the personal debriefs of the team. The ingestion keeps only the members whose handlers consent (ADR-041).
 */
@Getter
@Setter
public abstract class DebriefEvent extends DcisObjectEvent {
    /** The briefing of the debrief. */
    private UUID briefing;
    /** The outcome: {@code FAILED}, {@code SUCCESS}, {@code GOOD}, or {@code OUTSTANDING}. */
    private String success;
    /** The description of the whole debrief. */
    private String description;
    /** The personal debriefs. */
    private List<PersonalDebrief> team = new ArrayList<>();
    /** The Core Earth Date (CED), a day without a time zone, or {@code null}. */
    private LocalDate ced;

    /**
     * The personal debrief of an operative.
     */
    @Getter
    @Setter
    public static class PersonalDebrief {
        /** The operative. */
        private UUID operative;
        /** The personal debrief, or {@code null}. */
        private String description;
        /** The personal outcome, or {@code null}. */
        private String success;
    }
}
