/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Campaign;

import java.time.LocalDate;
import java.util.Optional;

/** Driving port: reads the campaign (ADR-062). Everybody may read it. */
public interface CampaignQuery {
    /**
     * @return the campaign; empty if the data load has not brought it yet.
     */
    Optional<Campaign> current();

    /**
     * The current Core Earth Date (CED), the default of the CED of every new object.
     *
     * @return the CED of the campaign; {@link Campaign#START} without a campaign.
     */
    LocalDate currentCed();
}
