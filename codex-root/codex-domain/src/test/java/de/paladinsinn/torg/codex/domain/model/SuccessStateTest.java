/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SuccessStateTest {
    @Test
    void listsTheDegreesOfSuccessInAscendingOrder() {
        assertThat(SuccessState.values()).containsExactly(
                SuccessState.NONE,
                SuccessState.FAILED,
                SuccessState.SUCCESS,
                SuccessState.GOOD,
                SuccessState.OUTSTANDING);
    }

    @Test
    void resolvesStoredNames() {
        assertThat(SuccessState.valueOf("GOOD")).isSameAs(SuccessState.GOOD);
    }
}
