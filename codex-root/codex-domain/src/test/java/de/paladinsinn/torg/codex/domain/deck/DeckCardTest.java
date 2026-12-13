/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class DeckCardTest {

    @Test
    void lowercasesBoosterCodeForTheAssetFileName() {
        assertThat(new DeckCard("IE-AY01", "infiniverse-jay-rutley-booster-aysle", 1).assetFileName())
                .isEqualTo("ie-ay01");
    }

    @Test
    void lowercasesSuffixedCode() {
        assertThat(new DeckCard("01-A", "aysle-drama", 1).assetFileName()).isEqualTo("01-a");
    }

    @Test
    void leavesPlainNumericCodeUnchanged() {
        assertThat(new DeckCard("01", "deck-core", 1).assetFileName()).isEqualTo("01");
    }

    @Test
    void lowercasingIsLocaleIndependentAndNeverProducesADottedI() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.of("tr"));
            assertThat(new DeckCard("IE-AY01", "infiniverse-jay-rutley-booster-aysle", 1).assetFileName())
                    .isEqualTo("ie-ay01");
        } finally {
            Locale.setDefault(previous);
        }
    }
}
