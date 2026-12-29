/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.Campaign;

import java.util.Objects;

/**
 * The campaign changed (ADR-060, ADR-062).
 *
 * @param change   the kind of change.
 * @param campaign the campaign after the change.
 * @param history  the history entries of the use case.
 */
public record CampaignEvent(DcisChange change, Campaign campaign, EventHistory history) implements HistoryEvent {
    /** Validates the event. */
    public CampaignEvent {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(history, "history");
    }
}
