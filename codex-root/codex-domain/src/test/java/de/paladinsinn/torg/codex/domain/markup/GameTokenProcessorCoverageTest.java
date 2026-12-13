/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers empty input handling of {@link GameTokenProcessor}.
 */
class GameTokenProcessorCoverageTest {

    @Test
    void emptyInputYieldsEmptyOutput() {
        assertThat(new GameTokenProcessor().process("")).isEmpty();
    }
}
