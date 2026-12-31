/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * The new values of the campaign (ADR-062); a missing list is empty.
 *
 * @param name             the name.
 * @param shortDescription the short description.
 * @param ced              the current Core Earth Date.
 * @param heroFactions     the slugs of the factions of the heroes.
 * @param villainFactions  the slugs of the factions of the villains.
 * @param historyEntry     the text of the history entry.
 */
public record CampaignWriteDto(
        @Nullable String name,
        @Nullable String shortDescription,
        @Nullable LocalDate ced,
        @Nullable List<String> heroFactions,
        @Nullable List<String> villainFactions,
        @Nullable String historyEntry
) {
}
