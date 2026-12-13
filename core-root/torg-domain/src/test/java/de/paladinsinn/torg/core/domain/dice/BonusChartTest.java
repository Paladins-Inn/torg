/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class BonusChartTest {
    private final BonusChart chart = new BonusChart();

    @ParameterizedTest(name = "roll {0} gives bonus {1}")
    @CsvSource({
            "-3,0", "0,0",
            "1,-10", "2,-8", "3,-6", "4,-6", "5,-4", "6,-4", "7,-2", "8,-2",
            "9,-1", "10,-1", "11,0", "12,0", "13,1", "14,1",
            "15,2", "16,3", "17,4", "18,5", "19,6",
            "20,7", "24,7", "25,8", "29,8", "30,9", "35,10", "60,15"
    })
    void looksUpTheBonus(final int roll, final int bonus) {
        assertThat(chart.lookup(roll)).isEqualTo(bonus);
    }
}
