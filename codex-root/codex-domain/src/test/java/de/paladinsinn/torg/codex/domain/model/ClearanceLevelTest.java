/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the persistence value parsing of {@link ClearanceLevel}.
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
}
