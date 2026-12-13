/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Base for the Torg d20 variants.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public abstract class TorgD20Base implements Die {
    private static final int SIDES = 20;

    private final RandomGenerator random;

    /**
     * @param random the source of randomness.
     */
    protected TorgD20Base(final RandomGenerator random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * @return a single d20 roll between 1 and 20 (inclusive).
     */
    protected int rollSingle() {
        return random.nextInt(1, SIDES + 1);
    }

    @Override
    public boolean isNumericDie() {
        return true;
    }

    @Override
    public Optional<LookupTable> getLookupTable() {
        return Optional.of(new BonusChart());
    }

    /**
     * @param roll a single d20 roll.
     * @return {@code true} if the roll explodes (10 or 20).
     */
    protected static boolean explodes(final int roll) {
        return roll == 10 || roll == SIDES;
    }
}
