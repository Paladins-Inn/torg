/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.rules;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DifficultyNumberTest {
    @Test
    void holdsLevelAndText() {
        DifficultyNumber dn = new DifficultyNumber("Standard", "a test against the standard difficulty");

        assertThat(dn.level()).isEqualTo("Standard");
        assertThat(dn.text()).isEqualTo("a test against the standard difficulty");
    }

    @Test
    void comparesByValue() {
        assertThat(new DifficultyNumber("12", null)).isEqualTo(new DifficultyNumber("12", null))
                .isNotEqualTo(new DifficultyNumber("14", null));
    }
}
