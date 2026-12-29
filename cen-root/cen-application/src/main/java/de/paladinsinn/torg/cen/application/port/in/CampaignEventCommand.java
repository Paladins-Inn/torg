/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Campaign;

/**
 * Driving port of the received events of the campaign (ADR-065).
 */
public interface CampaignEventCommand {
    /**
     * Stores the state of the campaign. The call is idempotent: a stale or repeated event changes nothing, and so does an
     * event of another campaign.
     *
     * @param campaign the state of the campaign after the event.
     * @return {@code true} if the state is newer than the stored one.
     */
    boolean update(Campaign campaign);
}
