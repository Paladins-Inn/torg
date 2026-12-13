/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

/**
 * The Torg Eternity bonus chart translating a d20 total into the bonus.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class BonusChart implements LookupTable {
    private static final int BONUS_CHART_STEP = 5;

    @Override
    public int lookup(final int roll) {
        return switch (roll) {
            case 14, 13 -> 1;
            case 12, 11 -> 0;
            case 10, 9 -> -1;
            case 8, 7 -> -2;
            case 6, 5 -> -4;
            case 4, 3 -> -6;
            case 2 -> -8;
            case 1 -> -10;
            default -> lookupOpenEnded(roll);
        };
    }

    private static int lookupOpenEnded(final int roll) {
        if (roll >= 20) {
            return 7 + (roll - 20) / BONUS_CHART_STEP;
        }
        if (roll >= 15) {
            return 2 + (roll - 15) % BONUS_CHART_STEP;
        }
        return 0;
    }
}
