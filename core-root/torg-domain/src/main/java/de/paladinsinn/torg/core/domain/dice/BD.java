/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The Torg bonus die: a d6 that rolls again on 6, where every 6 only counts as 5.
 *
 * @author klenkes74
 * @since 1.0.0
 */
@RequiredArgsConstructor
public class BD implements Die {
    private static final int SIDES = 6;

    @NonNull
    private final RandomGenerator random;

    /** Creates the die with the default random generator. */
    // Explicit constructor: overload that delegates with the default random generator; Lombok generates the full constructor.
    public BD() {
        this(RandomGenerator.getDefault());
    }

    @Override
    public boolean isNumericDie() {
        return true;
    }

    @Override
    public DieResult roll() {
        int total = 0;
        List<String> rolls = new ArrayList<>(5);
        int roll;
        do {
            roll = random.nextInt(1, SIDES + 1);
            if (roll == SIDES) {
                total--; // only add 5 to the total instead of 6.
            }
            total += roll;
            rolls.add(Integer.toString(roll, 10));
        } while (roll == SIDES);

        return new DieResult(getDieType(), Integer.toString(total, 10), rolls);
    }
}
