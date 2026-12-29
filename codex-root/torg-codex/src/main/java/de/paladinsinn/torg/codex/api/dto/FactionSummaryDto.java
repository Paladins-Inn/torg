/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;

import java.util.List;
import java.util.UUID;

/**
 * Summary of a faction.
 *
 * @param id             the stable id
 * @param slug           the stable slug
 * @param name           the name
 * @param cosm           the cosm
 * @param clearanceLevel the clearance level, or {@code null}
 * @param publications   the publications that the faction is bound to
 * @param systemName     the name of the information system of the faction, or {@code null}
 */
public record FactionSummaryDto(
        UUID id,
        String slug,
        String name,
        CosmRefDto cosm,
        ClearanceLevel clearanceLevel,
        List<PublicationRefDto> publications,
        String systemName) {
}
