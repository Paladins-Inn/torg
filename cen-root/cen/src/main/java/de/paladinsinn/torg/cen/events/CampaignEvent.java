/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * The state of the campaign of the DCIS (event catalogue, area {@code campaign}). It declares only the fields that Core
 * Earth News uses (ADR-065).
 */
@Getter
@Setter
public abstract class CampaignEvent extends DcisObjectEvent {
    /** The slug; it never changes. */
    private String slug;
    /** The current Core Earth Date (CED), a day without a time zone. */
    private LocalDate ced;
}
