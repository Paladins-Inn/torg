/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Campaign;

/** Driving port: changes the campaign (ADR-062). Nobody creates or deletes it. */
public interface CampaignCommand {
    /**
     * Changes the name, the short description, the CED, and the factions of the campaign. The slug never changes.
     *
     * @param changes      the campaign with the new values; its version has no effect, the last save wins.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller, {@code ORGA} or {@code ADMIN}.
     * @return the changed campaign.
     * @throws OperativeAccessDeniedException if the caller has neither role.
     * @throws CampaignNotFoundException      if there is no campaign.
     * @throws ConcurrentChangeException      if another user saves the campaign at the same moment.
     * @throws InvalidCampaignException       if the campaign or the text violates the rules.
     */
    Campaign update(Campaign changes, String historyEntry, OperativeCaller caller);
}
