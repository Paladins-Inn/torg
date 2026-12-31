/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The data of the events of a briefing (area {@code briefing}). The commander, the location, the places, and the team
 * are not read: they name persons and places of a game. The mission is the parent of the briefing, so its debriefs get
 * the name of the mission.
 */
@Getter
@Setter
public abstract class BriefingEvent extends DcisObjectEvent {
    /** The slug of the faction. */
    private String faction;
    /** The date of the game. */
    private OffsetDateTime date;
    /** The Core Earth Date (CED), a day without a time zone, or {@code null}. */
    private LocalDate ced;
    /** The mission of the briefing. */
    private UUID mission;
}
