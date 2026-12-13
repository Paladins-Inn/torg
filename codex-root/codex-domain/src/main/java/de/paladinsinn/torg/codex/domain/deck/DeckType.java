/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The kind of physical card deck (ADR-032).
 */
@Getter
@RequiredArgsConstructor
public enum DeckType {
    COSM("Cosm Deck", "bi-globe2"),
    DRAMA("Drama Deck", "bi-film"),
    DESTINY("Destiny Deck", "bi-stars"),
    MAGIC_ITEM("Magic Item Deck", "bi-gem"),
    CYBERWARE("Cyberware Deck", "bi-cpu"),
    PROGRAM("Cyberdeck Program Deck", "bi-hdd-network"),
    INJURY("Injury Deck", "bi-bandaid");

    private final String displayName;
    private final String icon;
}
