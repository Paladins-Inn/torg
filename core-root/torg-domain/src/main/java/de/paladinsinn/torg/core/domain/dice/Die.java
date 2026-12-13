/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A die that can be rolled.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public interface Die {
    /**
     * Rolls the die once.
     *
     * @return the result of the roll.
     */
    DieResult roll();

    /**
     * Rolls the die several times.
     *
     * @param number the number of rolls.
     * @return the results in rolling order.
     */
    default List<DieResult> roll(final int number) {
        List<DieResult> results = new ArrayList<>(Math.max(number, 0));
        for (int i = 1; i <= number; i++) {
            results.add(roll());
        }
        return List.copyOf(results);
    }

    /**
     * @return the lookup table to translate the roll total, if the die uses one.
     */
    default Optional<LookupTable> getLookupTable() {
        return Optional.empty();
    }

    /**
     * @return the type name of the die.
     */
    default String getDieType() {
        return getClass().getSimpleName();
    }

    /**
     * @return {@code true} if the die results are numeric.
     */
    boolean isNumericDie();
}
