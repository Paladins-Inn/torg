/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BDTest {
    @Test
    void rollsWithinOneToSix() {
        ScriptedRandom random = new ScriptedRandom(4);

        DieResult result = new BD(random).roll();

        assertThat(result).isEqualTo(new DieResult("BD", "4", List.of("4")));
        assertThat(random.requestedBounds()).singleElement().satisfies(bounds -> {
            assertThat(bounds[0]).isEqualTo(1);
            assertThat(bounds[1]).isEqualTo(7);
        });
    }

    @Test
    void explodesOnSixWhichCountsAsFive() {
        DieResult result = new BD(new ScriptedRandom(6, 6, 2)).roll();

        assertThat(result.total()).isEqualTo("12");
        assertThat(result.rolls()).containsExactly("6", "6", "2");
    }

    @Test
    void hasNoLookupTableAndIsNumeric() {
        BD die = new BD();

        assertThat(die.isNumericDie()).isTrue();
        assertThat(die.getLookupTable()).isEmpty();
        assertThat(Integer.parseInt(die.roll().total())).isPositive();
    }
}
