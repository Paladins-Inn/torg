/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import de.paladinsinn.torg.codex.data.model.ClearanceLevel;

import java.util.List;
import java.util.UUID;

public record MiracleListDetailDto(
        UUID id,
        String name,
        CosmRefDto cosm,
        ClearanceLevel clearanceLevel,
        List<PublicationRefDto> publications,
        String unlockingPerk,
        List<UUID> miracles,
        String text,
        String notes,
        String disableIf) {
}
