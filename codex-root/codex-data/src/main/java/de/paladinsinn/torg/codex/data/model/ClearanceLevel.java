/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Access clearance levels for product-gated content in the Torg Eternity Codex.
 *
 * <p>Each level carries the full written-out name as well as the corresponding
 * Greek symbol used in the source data.  The {@link #symbol} is the value
 * persisted in the database via {@link ClearanceLevelConverter}.</p>
 *
 * <p>Levels in ascending order: ALPHA &lt; BETA &lt; GAMMA &lt; DELTA &lt; OMEGA.</p>
 */
@Getter
@RequiredArgsConstructor
public enum ClearanceLevel {

    /** α – lowest clearance, generally available to all Storm Knights. */
    ALPHA("alpha", "α"),

    /** β – second tier, campaign / sourcebook content. */
    BETA("beta", "β"),

    /** γ – third tier, advanced or restricted material. */
    GAMMA("gamma", "γ"),

    /** Δ – fourth tier, highly classified content. */
    DELTA("delta", "Δ"),

    /** Ω – highest clearance, top-secret Storm Knight intel. */
    OMEGA("omega", "Ω");

    // -------------------------------------------------------------------------

    /** The lower-case English full name of this level. */
    private final String fullName;

    /**
     * The Greek symbol used for this level.
     *
     * <p>This is also the value stored in the database column.</p>
     */
    private final String symbol;

    /**
     * Resolves a database value (symbol or upper-case name) to the corresponding
     * enum constant, or {@code null} if the value is blank/null.
     *
     * @throws IllegalArgumentException if the value is non-blank but not recognised
     */
    public static ClearanceLevel fromDb(String value) {
        // if it is not set, it is ALPHA.
        if (value == null || value.isBlank()) {
            return ALPHA;
        }

        for (final ClearanceLevel c : values()) {
            // The full name is the lower-case name, so the case-insensitive name check covers it.
            if (c.symbol.equals(value) || c.name().equalsIgnoreCase(value)) {
                return c;
            }
        }

        throw new IllegalArgumentException("Unknown ClearanceLevel value: " + value);
    }
}
