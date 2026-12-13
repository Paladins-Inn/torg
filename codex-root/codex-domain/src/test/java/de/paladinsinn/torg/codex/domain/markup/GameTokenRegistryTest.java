/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies token lookup of {@link GameTokenRegistry}.
 */
class GameTokenRegistryTest {

    @Test
    void knowsRegisteredTokensCaseInsensitively() {
        assertThat(GameTokenRegistry.isKnown("Shock")).isTrue();
        assertThat(GameTokenRegistry.isKnown("possibility")).isTrue();
        assertThat(GameTokenRegistry.isKnown("dragon")).isFalse();
    }

    @Test
    void mapsTokensToCssClassesWithUnknownFallback() {
        assertThat(GameTokenRegistry.cssClassFor("WOUNDS")).isEqualTo("game-token-wound");
        assertThat(GameTokenRegistry.cssClassFor("dragon")).isEqualTo("game-token-unknown");
    }
}
