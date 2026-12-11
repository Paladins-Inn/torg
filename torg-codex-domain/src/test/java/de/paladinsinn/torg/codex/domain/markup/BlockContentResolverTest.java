/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import de.paladinsinn.torg.codex.domain.markup.BlockContentResolver.BlockContent;
import de.paladinsinn.torg.codex.domain.markup.BlockContentResolver.Field;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockContentResolverTest {

    @Test
    void canonicalConstructorNormalizesNullFieldsAndRequiredProductLabelsToEmptyLists() {
        BlockContent content = new BlockContent("Title", "/x/y", null, null, false, null);

        assertTrue(content.fields().isEmpty());
        assertTrue(content.requiredProductLabels().isEmpty());
    }

    @Test
    void lockedFactoryProducesALockedEmptyContent() {
        BlockContent content = BlockContent.locked("Secret", "/threats/secret", List.of("Sourcebook Aysle"));

        assertTrue(content.locked());
        assertTrue(content.fields().isEmpty());
        assertEquals(List.of("Sourcebook Aysle"), content.requiredProductLabels());
    }

    @Test
    void withFieldsFactoryProducesAnUnlockedFieldContent() {
        BlockContent content = BlockContent.withFields(
                "Ape", "/threats/ape", List.of(new Field("Toughness", "9", false)));

        assertEquals(1, content.fields().size());
        assertEquals("9", content.fields().getFirst().rawValue());
        assertTrue(content.requiredProductLabels().isEmpty());
    }

    @Test
    void withProseFactoryProducesAnUnlockedProseContent() {
        BlockContent content = BlockContent.withProse("Mask", "/items/mask", "A plain mask.");

        assertEquals("A plain mask.", content.proseRawMarkup());
        assertTrue(content.fields().isEmpty());
    }
}
