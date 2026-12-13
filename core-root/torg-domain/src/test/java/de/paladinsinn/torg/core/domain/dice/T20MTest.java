/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class T20MTest {
    @Test
    void firstRollIsTakenAsIs() {
        DieResult result = new T20M(new ScriptedRandom(4)).roll();

        assertThat(result.total()).isEqualTo("4");
        assertThat(result.dieType()).isEqualTo("T20M");
    }

    @Test
    void rerollsBelowTenCountAsTen() {
        DieResult result = new T20M(new ScriptedRandom(10, 3)).roll();

        assertThat(result.total()).isEqualTo("20");
        assertThat(result.rolls()).containsExactly("10", "3");
    }

    @Test
    void rerollsOfTenOrMoreAreAddedAsRolled() {
        DieResult result = new T20M(new ScriptedRandom(20, 15)).roll();

        assertThat(result.total()).isEqualTo("35");
    }

    @Test
    void defaultConstructorRollsWithinRange() {
        T20M die = new T20M();

        assertThat(Integer.parseInt(die.roll().total())).isPositive();
        assertThat(die.getLookupTable()).isPresent();
    }
}
