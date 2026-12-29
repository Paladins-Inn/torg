/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The submitted form of the campaign (ADR-062).
 *
 * @param name             the name.
 * @param shortDescription the short description.
 * @param ced              the current Core Earth Date as {@code YYYY-MM-DD}.
 * @param heroFactions     the slugs of the factions of the heroes; {@code null} for none.
 * @param villainFactions  the slugs of the factions of the villains; {@code null} for none.
 * @param historyEntry     the text of the history entry.
 */
public record CampaignFormInput(String name, String shortDescription, String ced,
                                List<String> heroFactions, List<String> villainFactions, String historyEntry) {
    /** Replaces a missing choice by an empty one. */
    public CampaignFormInput {
        heroFactions = heroFactions == null ? List.of() : List.copyOf(heroFactions);
        villainFactions = villainFactions == null ? List.of() : List.copyOf(villainFactions);
    }
}
