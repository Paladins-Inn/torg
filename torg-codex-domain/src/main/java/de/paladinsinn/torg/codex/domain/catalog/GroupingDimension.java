/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Structured grouping and facet dimensions used for generic catalog filtering and group-specific
 * usage counters (FR-016, FR-017).
 */
@Getter
@RequiredArgsConstructor
public enum GroupingDimension {
    PERK_GROUP("perk-group", "group", "Perk Group"),
    SPELL_LIST("spell-list", "list", "Spell List"),
    MIRACLE_LIST("miracle-list", "list", "Miracle List"),
    POWER_LIST("power-list", "list", "Power List"),
    TAG("tag", "tag", "Tag"),
    ITEM_TYPE("item-type", "type", "Item Type"),
    VEHICLE_TYPE("vehicle-type", "type", "Vehicle Type"),
    CLEARANCE("clearance", "clearance", "Clearance"),
    RACE("race", "race", "Race");

    private final String tag;
    private final String queryParam;
    private final String displayName;
}
