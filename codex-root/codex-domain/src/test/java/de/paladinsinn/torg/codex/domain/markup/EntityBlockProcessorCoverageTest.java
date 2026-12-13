/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers rendering of field rows whose raw values are missing in {@link EntityBlockProcessor}.
 */
class EntityBlockProcessorCoverageTest {

    private static EntityBlockProcessor processorFor(final BlockContentResolver resolver) {
        return new EntityBlockProcessor(resolver, new ConditionalBlockProcessor(), new EntityReferenceProcessor(),
                new RawHtmlProcessor(), new GameTokenProcessor(), new MarkdownProcessor());
    }

    @Test
    void missingPlainAndMarkupValuesRenderAsEmptyCells() {
        EntityBlockProcessor processor = processorFor((area, slug) -> Optional.of(
                BlockContentResolver.BlockContent.withFields("Ape", "/threats/ape", List.of(
                        new BlockContentResolver.Field("Shock", null, false),
                        new BlockContentResolver.Field("Perks", null, true)))));

        String result = processor.process("[BLOCK:threat:ape]", Set.of());

        assertThat(result).contains("<td>Shock</td><td></td>").contains("<td>Perks</td><td></td>");
    }
}
