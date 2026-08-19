/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import lombok.Getter;

@Getter
public enum ClearanceLevel {
    ALPHA("alpha", "α"),
    BETA("beta", "β"),
    GAMMA("gamma", "γ"),
    DELTA("delta", "Δ"),
    OMEGA("omega", "Ω");

    /**
     *  Returns the full name of this clearance level.
     */
    private final String fullName;
    /**
     *  Returns the symbol of this clearance level.
     */
    private final String symbol;

    ClearanceLevel(String fullName, String symbol) {
        this.fullName = fullName;
        this.symbol = symbol;
    }

    /**
     * Resolves a clearance level from its stored name or symbol.
     *
     * @param value the stored value
     * @return the matching clearance level
     * @throws IllegalArgumentException when the value does not identify a clearance level
     */
    @SuppressWarnings("unused")
    public static ClearanceLevel fromDb(String value) {
        if (value == null || value.isBlank()) {
            return ALPHA;
        }

        for (ClearanceLevel clearanceLevel : values()) {
            if (clearanceLevel.symbol.equals(value)
                    || clearanceLevel.name().equalsIgnoreCase(value)
                    || clearanceLevel.fullName.equalsIgnoreCase(value)) {
                return clearanceLevel;
            }
        }

        throw new IllegalArgumentException("Unknown ClearanceLevel value: " + value);
    }
}
