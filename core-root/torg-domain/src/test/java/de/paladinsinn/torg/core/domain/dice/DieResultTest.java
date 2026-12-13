/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class DieResultTest {
    @Test
    void displaysOnlyTheTotalForASingleRoll() {
        DieResult result = new DieResult("T20", "7", List.of("7"));

        assertThat(result.display()).isEqualTo("7");
        assertThat(result.shortDisplay()).isEqualTo("7");
    }

    @Test
    void displaysTheSingleRollsOfAnExplodingRoll() {
        DieResult result = new DieResult("T20", "25", List.of("10", "15"));

        assertThat(result.display()).isEqualTo("25[10,15]");
        assertThat(result.shortDisplay()).isEqualTo("25");
    }

    @Test
    void treatsMissingRollsAsEmptyAndCopiesThem() {
        assertThat(new DieResult("BD", "0", null).rolls()).isEmpty();

        List<String> rolls = new ArrayList<>(List.of("1"));
        DieResult result = new DieResult("BD", "1", rolls);
        rolls.add("2");

        assertThat(result.rolls()).containsExactly("1");
    }

    @Test
    void requiresTypeAndTotal() {
        assertThatNullPointerException().isThrownBy(() -> new DieResult(null, "1", List.of()));
        assertThatNullPointerException().isThrownBy(() -> new DieResult("BD", null, List.of()));
    }
}
