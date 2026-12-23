/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the database value resolution of {@link ClearanceLevel}. */
class ClearanceLevelTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankValuesResolveToAlpha(String value) {
        assertThat(ClearanceLevel.fromDb(value)).isEqualTo(ClearanceLevel.ALPHA);
    }

    @ParameterizedTest
    @EnumSource(ClearanceLevel.class)
    void symbolResolvesToTheLevel(ClearanceLevel level) {
        assertThat(ClearanceLevel.fromDb(level.getSymbol())).isEqualTo(level);
    }

    @ParameterizedTest
    @EnumSource(ClearanceLevel.class)
    void nameResolvesIgnoringCase(ClearanceLevel level) {
        assertThat(ClearanceLevel.fromDb(level.name())).isEqualTo(level);
        assertThat(ClearanceLevel.fromDb(level.getFullName())).isEqualTo(level);
        assertThat(ClearanceLevel.fromDb(level.getFullName().toUpperCase())).isEqualTo(level);
    }

    @Test
    void unknownValueIsRejected() {
        assertThatThrownBy(() -> ClearanceLevel.fromDb("zeta"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zeta");
    }
}
