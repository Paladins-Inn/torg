/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class DeckTypeTest {

    @ParameterizedTest
    @EnumSource(DeckType.class)
    void everyDeckTypeHasANonBlankDisplayNameAndABootstrapIcon(final DeckType type) {
        assertThat(type.getDisplayName()).isNotBlank();
        assertThat(type.getIcon()).startsWith("bi-");
    }

    @Test
    void hasExactlySevenDeckTypes() {
        assertThat(DeckType.values()).hasSize(7);
    }
}
