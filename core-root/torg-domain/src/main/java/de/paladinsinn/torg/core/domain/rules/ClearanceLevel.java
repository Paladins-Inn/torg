/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.rules;

import lombok.Getter;

/**
 * The clearance levels of the Delphi Council, from alpha to omega.
 *
 * <p>Part of the Torg rules kernel (ADR-033): the Torg Codex marks catalog entries with it. The XP thresholds
 * derive the clearance of a character from its experience.</p>
 */
@Getter
public enum ClearanceLevel {
    ALPHA("alpha", "α", 0),
    BETA("beta", "β", 50),
    GAMMA("gamma", "γ", 200),
    DELTA("delta", "Δ", 500),
    OMEGA("omega", "Ω", 1000);

    /**
     *  Returns the full name of this clearance level.
     */
    private final String fullName;
    /**
     *  Returns the symbol of this clearance level.
     */
    private final String symbol;

    /**
     *  Returns the XP this clearance level starts at.
     */
    private final long xp;

    ClearanceLevel(String fullName, String symbol, long xp) {
        this.fullName = fullName;
        this.symbol = symbol;
        this.xp = xp;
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
                    || clearanceLevel.name().equalsIgnoreCase(value)) {
                return clearanceLevel;
            }
        }

        throw new IllegalArgumentException("Unknown ClearanceLevel value: " + value);
    }

    /**
     * Derives the clearance level from the accumulated XP.
     *
     * @param xp the accumulated XP; every value below the threshold of {@link #BETA}, including negative values,
     *           gives {@link #ALPHA}
     * @return the highest clearance level whose threshold the XP reach
     */
    public static ClearanceLevel fromXp(long xp) {
        ClearanceLevel result = ALPHA;
        for (ClearanceLevel clearanceLevel : values()) {
            if (xp >= clearanceLevel.getXp()) {
                result = clearanceLevel;
            } else {
                break;
            }
        }
        return result;
    }
}
