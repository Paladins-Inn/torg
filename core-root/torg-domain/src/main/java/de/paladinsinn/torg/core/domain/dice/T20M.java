/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The Torg d20 variant where every re-roll below 10 counts as 10.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public class T20M extends TorgD20Base {
    /** Creates the die with the default random generator. */
    // Explicit constructor: overload that delegates with the default random generator, and the other passes the argument to the super class.
    public T20M() {
        this(RandomGenerator.getDefault());
    }

    /**
     * @param random the source of randomness.
     */
    // Explicit constructor: overload that delegates with the default random generator, and the other passes the argument to the super class.
    public T20M(final RandomGenerator random) {
        super(random);
    }

    @Override
    public DieResult roll() {
        int total = 0;
        List<String> rolls = new ArrayList<>(5);
        int roll;
        do {
            roll = rollSingle();
            if (total > 0 && roll < 10) {
                total += (10 - roll);
            }
            total += roll;
            rolls.add(Integer.toString(roll, 10));
        } while (explodes(roll));

        return new DieResult(getDieType(), Integer.toString(total, 10), rolls);
    }
}
