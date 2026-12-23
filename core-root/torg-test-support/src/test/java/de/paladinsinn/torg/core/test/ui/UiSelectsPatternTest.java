/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pattern of an exact label, which Playwright runs as a JavaScript regular expression; no browser needed.
 */
class UiSelectsPatternTest {
    @Test
    void specialCharactersMatchThemselves() {
        String label = "A (b) [c] {d} ^e$ f.g|h?i*j+k\\l/m-n";

        assertThat(UiSelects.exactly(label).matcher(label).matches()).isTrue();
        assertThat(UiSelects.exactly(label).pattern()).doesNotContain("\\Q");
    }

    @Test
    void onlyTheWholeLabelMatches() {
        assertThat(UiSelects.exactly("Harbour 1").matcher("Harbour 12").matches()).isFalse();
        assertThat(UiSelects.exactly("Harbour 1.").matcher("Harbour 1x").matches()).isFalse();
    }
}
