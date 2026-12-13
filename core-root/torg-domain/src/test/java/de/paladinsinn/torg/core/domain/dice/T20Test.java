/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class T20Test {
    @Test
    void rollsASingleValueWithinOneToTwenty() {
        ScriptedRandom random = new ScriptedRandom(7);

        DieResult result = new T20(random).roll();

        assertThat(result).isEqualTo(new DieResult("T20", "7", java.util.List.of("7")));
        assertThat(random.requestedBounds()).singleElement().satisfies(bounds -> {
            assertThat(bounds[0]).isEqualTo(1);
            assertThat(bounds[1]).isEqualTo(21);
        });
    }

    @Test
    void explodesOnTenAndTwenty() {
        DieResult result = new T20(new ScriptedRandom(10, 20, 3)).roll();

        assertThat(result.total()).isEqualTo("33");
        assertThat(result.rolls()).containsExactly("10", "20", "3");
        assertThat(result.display()).isEqualTo("33[10,20,3]");
    }

    @Test
    void rollsSeveralTimes() {
        assertThat(new T20(new ScriptedRandom(1, 2, 3)).roll(3))
                .extracting(DieResult::total)
                .containsExactly("1", "2", "3");
    }

    @Test
    void rollingZeroOrNegativeTimesGivesNoResults() {
        T20 die = new T20(new ScriptedRandom());

        assertThat(die.roll(0)).isEmpty();
        assertThat(die.roll(-1)).isEmpty();
    }

    @Test
    void usesTheBonusChartAndIsNumeric() {
        T20 die = new T20();

        assertThat(die.isNumericDie()).isTrue();
        assertThat(die.getDieType()).isEqualTo("T20");
        assertThat(die.getLookupTable()).get().isInstanceOf(BonusChart.class);
        assertThat(Integer.parseInt(die.roll().total())).isPositive();
    }
}
