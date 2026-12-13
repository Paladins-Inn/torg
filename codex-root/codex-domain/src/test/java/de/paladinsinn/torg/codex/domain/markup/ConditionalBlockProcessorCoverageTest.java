/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers construct listing and {@code null} handling of {@link ConditionalBlockProcessor}.
 */
class ConditionalBlockProcessorCoverageTest {

    @Test
    void listsWellFormedAndMalformedConditionalConstructsInOrder() {
        assertThat(ConditionalBlockProcessor.constructs("<IF:a>x</IF> then <if:b>y</if> and < IF"))
                .containsExactly("<IF:a>", "</IF>", "<if", "</if", "< IF");
    }

    @Test
    void listsNothingForNullOrPlainText() {
        assertThat(ConditionalBlockProcessor.constructs(null)).isEmpty();
        assertThat(ConditionalBlockProcessor.constructs("plain")).isEmpty();
    }

    @Test
    void nullTextHasNoDependencies() {
        assertThat(ConditionalBlockProcessor.dependencies(null)).contains(Set.of());
    }

    @Test
    void gatedBlockOutputDiffersBetweenOwnerAndNonOwner() {
        ConditionalBlockProcessor processor = new ConditionalBlockProcessor();
        String text = "A<IF:aysle>B</IF><IF:!aysle>C</IF>";

        assertThat(processor.process(text, Set.of("aysle"))).isEqualTo("AB");
        assertThat(processor.process(text, Set.of())).isEqualTo("AC");
    }
}
