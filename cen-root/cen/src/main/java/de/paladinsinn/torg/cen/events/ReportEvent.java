/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * The data of the events of a report (area {@code report}). The commander, the note, and the team with its personal
 * debriefs are not read.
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
}
