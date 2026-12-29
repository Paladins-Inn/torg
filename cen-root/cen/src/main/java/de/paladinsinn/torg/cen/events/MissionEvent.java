/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * The data of the events of a mission (area {@code mission}). The period, the DriveThruRPG link, and the success
 * criteria are not read.
 */
@Getter
@Setter
public abstract class MissionEvent extends DcisObjectEvent {
    /** The name of the mission. */
    private String name;
    /** The description. */
    private String description;
    /** The slugs of the factions. */
    private List<String> factions;
    /** The start of the availability. */
    private OffsetDateTime start;
    /** Whether the mission is published in the DCIS. */
    private boolean published;
    /** The title image, or {@code null}. */
    private String imageUrl;
    /** The Core Earth Date (CED), a day without a time zone, or {@code null}. */
    private LocalDate ced;
}
