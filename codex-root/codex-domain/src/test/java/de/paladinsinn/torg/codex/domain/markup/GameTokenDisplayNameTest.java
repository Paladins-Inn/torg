/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the readable names of game tokens (A11Y-24): the stronger tokens have names of their own, every other token
 * is named by its token name with a capital first letter; the CSS classes stay.
 */
class GameTokenDisplayNameTest {
    private final GameTokenProcessor processor = new GameTokenProcessor();

    @ParameterizedTest
    @CsvSource({
            "stymied2, Very stymied",
            "STYMIED2, Very stymied",
            "vulnerable2, Very vulnerable",
            "Vulnerable2, Very vulnerable",
            "shock, Shock",
            "SHOCK, Shock",
            "dragon, Dragon"
    })
    void theRegistryNamesEachToken(final String token, final String name) {
        assertThat(GameTokenRegistry.displayNameFor(token)).isEqualTo(name);
    }

    @ParameterizedTest
    @CsvSource({
            "stymied2, game-token-stymied2, Very stymied",
            "vulnerable2, game-token-vulnerable2, Very vulnerable"
    })
    void theStrongerTokensCarryTheirNameAsAccessibleNameAndTooltip(final String token, final String cssClass,
            final String name) {
        assertThat(processor.process("[" + token + "]"))
                .isEqualTo("<span class=\"game-token " + cssClass + "\" role=\"img\" aria-label=\"" + name
                        + "\" title=\"" + name + "\"></span>");
    }
}
