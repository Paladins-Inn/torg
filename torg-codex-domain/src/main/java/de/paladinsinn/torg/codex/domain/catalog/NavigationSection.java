/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Top-level navigation groupings of the Torg Codex reader interface.
 */
@Getter
@RequiredArgsConstructor
public enum NavigationSection {
    STORM_KNIGHTS("storm-knights", "Storm Knights", "bi-person-badge"),
    GEAR_AND_VEHICLES("gear-and-vehicles", "Gear & Vehicles", "bi-shield-shaded"),
    GAME_MASTER("game-master", "Game Master", "bi-compass"),
    REFERENCE("reference", "Reference", "bi-journal-text");

    private final String slug;
    private final String displayName;
    private final String icon;
}
