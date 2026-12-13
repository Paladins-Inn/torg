/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.List;
import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.Map;
import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.UUID;

/**
 * Full-detail representation used in single-entity endpoints ({@code GET /api/{entity}/{id}}).
 *
 * @param id             UUID of the entity
 * @param name           human-readable name
 * @param cosm           cosm/reality this entry belongs to ({@code id} + {@code name}), or {@code null}
 * @param clearanceLevel product clearance level, or {@code null}
 * @param publications   list of publication references ({@code id} + {@code title})
 * @param details        entity-type-specific fields (axioms, text, attributes, etc.)
 *                       All text fields are pre-rendered using the current user's product access.
 */
public record EntityDetailDto(
        UUID id,
        String name,
        CosmRefDto cosm,
        ClearanceLevel clearanceLevel,
        List<PublicationRefDto> publications,
        Map<String, Object> details) {
}

