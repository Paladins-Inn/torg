/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.List;
import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.UUID;


/**
 * Summary representation used in all list endpoints ({@code GET /api/{entity}}).
 *
 * @param id             UUID of the entity
 * @param name           human-readable name
 * @param cosm           cosm/reality this entry belongs to ({@code id} + {@code name}), or {@code null} if not applicable
 * @param clearanceLevel product clearance level, or {@code null} if publicly accessible
 * @param publications   list of publication references ({@code id} + {@code title}) for all
 *                       products this entry was published in
 */
public record EntitySummaryDto(
        UUID id,
        String name,
        CosmRefDto cosm,
        ClearanceLevel clearanceLevel,
        List<PublicationRefDto> publications) {
}

