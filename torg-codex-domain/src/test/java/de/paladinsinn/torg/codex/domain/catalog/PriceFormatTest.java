/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PriceFormatTest {

    @ParameterizedTest
    @MethodSource("cases")
    void formatsMoneyAndInfluence(Long money, Integer influence, String expected) {
        assertThat(PriceFormat.format(money, influence)).isEqualTo(expected);
    }

    static Stream<Arguments> cases() {
        return Stream.of(
                Arguments.of(300L, 12, "300 (12)"),
                Arguments.of(300L, null, "300"),
                Arguments.of(null, 12, "(12)"),
                Arguments.of(null, null, null),
                Arguments.of(2_000_000_000L, 46, "2000000000 (46)"),
                Arguments.of(0L, -2, "0 (-2)"));
    }

    @Test
    void bothAbsentIsNull() {
        assertThat(PriceFormat.format(null, null)).isNull();
    }
}
