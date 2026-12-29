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
import java.util.UUID;

/**
 * The data of the events of a decision point (area {@code decision-point}). The earliest start and the awards of the
 * rating are not read.
 */
@Getter
@Setter
public abstract class DecisionPointEvent extends DcisObjectEvent {
    /** The name of the decision point. */
    private String name;
    /** The short description. */
    private String shortDescription;
    /** The long text. */
    private String longText;
    /** The image of the image function of the DCIS, or {@code null}. */
    private UUID image;
    /** The target date. */
    private OffsetDateTime target;
    /** The slugs of the factions. */
    private List<String> factions;
    /** The time of the rating, or {@code null}. */
    private OffsetDateTime rated;
    /** The Core Earth Date (CED), a day without a time zone, or {@code null}. */
    private LocalDate ced;
}
