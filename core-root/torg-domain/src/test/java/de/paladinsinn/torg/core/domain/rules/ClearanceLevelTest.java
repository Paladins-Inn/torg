/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the persistence value parsing and the XP thresholds of {@link ClearanceLevel}.
 */
class ClearanceLevelTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void missingValueDefaultsToAlpha(final String value) {
        assertThat(ClearanceLevel.fromDb(value)).isEqualTo(ClearanceLevel.ALPHA);
    }

    @Test
    void nullDefaultsToAlpha() {
        assertThat(ClearanceLevel.fromDb(null)).isEqualTo(ClearanceLevel.ALPHA);
    }

    @Test
    void parsesSymbolsAndNamesIgnoringCase() {
        assertThat(ClearanceLevel.fromDb("β")).isEqualTo(ClearanceLevel.BETA);
        assertThat(ClearanceLevel.fromDb("Δ")).isEqualTo(ClearanceLevel.DELTA);
        assertThat(ClearanceLevel.fromDb("GAMMA")).isEqualTo(ClearanceLevel.GAMMA);
        assertThat(ClearanceLevel.fromDb("omega")).isEqualTo(ClearanceLevel.OMEGA);
    }

    @Test
    void rejectsUnknownValues() {
        assertThatThrownBy(() -> ClearanceLevel.fromDb("epsilon"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown ClearanceLevel value: epsilon");
    }

    @Test
    void exposesFullNameAndSymbol() {
        assertThat(ClearanceLevel.OMEGA.getFullName()).isEqualTo("omega");
        assertThat(ClearanceLevel.OMEGA.getSymbol()).isEqualTo("Ω");
    }

    @ParameterizedTest(name = "{0} starts at {1} XP")
    @CsvSource({"ALPHA, 0", "BETA, 50", "GAMMA, 200", "DELTA, 500", "OMEGA, 1000"})
    void exposesTheXpThreshold(final ClearanceLevel level, final long expected) {
        assertThat(level.getXp()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} XP gives clearance {1}")
    @CsvSource({
            Long.MIN_VALUE + ", ALPHA", "-1, ALPHA", "0, ALPHA", "49, ALPHA",
            "50, BETA", "199, BETA",
            "200, GAMMA", "499, GAMMA",
            "500, DELTA", "999, DELTA",
            "1000, OMEGA", Long.MAX_VALUE + ", OMEGA"
    })
    void derivesTheLevelFromTheXp(final long xp, final ClearanceLevel expected) {
        assertThat(ClearanceLevel.fromXp(xp)).isEqualTo(expected);
    }
}
