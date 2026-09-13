/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatCode;

class CharacterizationReplayBodyComparisonTest {
    @Test
    void acceptsJsonArraysWithDifferentElementOrder() {
        String expected = """
                [{"id":"first","values":[1,2]},{"id":"second","values":[3,4]}]
                """;
        String actual = """
                [{"id":"second","values":[4,3]},{"id":"first","values":[2,1]}]
                """;

        assertThatCode(() -> CharacterizationReplayTest.assertBody(Path.of("fixture.json"), expected, actual))
                .doesNotThrowAnyException();
    }
}
