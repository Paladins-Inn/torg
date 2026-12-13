/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * The result of a single (possibly exploding) die roll.
 *
 * @param dieType the type of the die rolled.
 * @param total   the total of the roll.
 * @param rolls   the single rolls the total consists of.
 * @author klenkes74
 * @since 1.0.0
 */
public record DieResult(String dieType, String total, List<String> rolls) {
    /**
     * Normalizes the result.
     *
     * @param dieType the type of the die rolled.
     * @param total   the total of the roll.
     * @param rolls   the single rolls the total consists of.
     */
    public DieResult {
        Objects.requireNonNull(dieType, "dieType");
        Objects.requireNonNull(total, "total");
        rolls = rolls == null ? List.of() : List.copyOf(rolls);
    }

    /**
     * @return the total followed by the single rolls if the die exploded (e.g. {@code 25[10,15]}).
     */
    public String display() {
        if (rolls.size() < 2) {
            return total;
        }

        StringJoiner joiner = new StringJoiner(",", "[", "]");
        rolls.forEach(joiner::add);
        return total + joiner;
    }

    /**
     * @return only the total.
     */
    public String shortDisplay() {
        return total;
    }
}
