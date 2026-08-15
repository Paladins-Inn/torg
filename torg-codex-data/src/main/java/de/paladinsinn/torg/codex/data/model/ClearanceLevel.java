/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

/**
 * Access clearance levels for product-gated content in the Torg Eternity Codex.
 *
 * <p>Each level carries the full written-out name as well as the corresponding
 * Greek symbol used in the source data.  The {@link #symbol} is the value
 * persisted in the database via {@link ClearanceLevelConverter}.</p>
 *
 * <p>Levels in ascending order: ALPHA &lt; BETA &lt; GAMMA &lt; DELTA &lt; OMEGA.</p>
 */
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

    private final String fullName;
    private final String symbol;

    ClearanceLevel(String fullName, String symbol) {
        this.fullName = fullName;
        this.symbol   = symbol;
    }

    /**
     * Returns the lower-case English full name of this level
     * (e.g. {@code "alpha"}, {@code "beta"}, …).
     */
    public String getFullName() {
        return fullName;
    }

    /**
     * Returns the Greek symbol used for this level
     * (e.g. {@code "α"}, {@code "β"}, {@code "γ"}, {@code "Δ"}, {@code "Ω"}).
     * This is also the value stored in the database column.
     */
    public String getSymbol() {
        return symbol;
    }

    /**
     * Resolves a database value (symbol or upper-case name) to the corresponding
     * enum constant, or {@code null} if the value is blank/null.
     *
     * @throws IllegalArgumentException if the value is non-blank but not recognised
     */
    public static ClearanceLevel fromDb(String value) {
        // if it is not set, it is ALPHA.
        if (value == null || value.isBlank()) return ALPHA;
        
        for (final ClearanceLevel c : values()) {
            if (c.symbol.equals(value) || c.name().equalsIgnoreCase(value) || c.fullName.equalsIgnoreCase(value)) {
                return c;
            }
        }

        throw new IllegalArgumentException("Unknown ClearanceLevel value: " + value);
    }
}

