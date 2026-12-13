/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor.Reference;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers reference extraction and empty input handling of {@link EntityReferenceProcessor}.
 */
class EntityReferenceProcessorCoverageTest {

    @Test
    void extractsKnownReferencesAndIgnoresUnknownTags() {
        assertThat(EntityReferenceProcessor.references(
                "See <perk:ace-pilot>, <dragon:smaug> and <spell:fireball> twice <spell:fireball>."))
                .containsExactlyInAnyOrder(
                        new Reference(EntityType.PERK, "ace-pilot"),
                        new Reference(EntityType.SPELL, "fireball"));
    }

    @Test
    void extractsNothingFromNullOrPlainText() {
        assertThat(EntityReferenceProcessor.references(null)).isEmpty();
        assertThat(EntityReferenceProcessor.references("plain text")).isEmpty();
    }

    @Test
    void processingEmptyTextYieldsEmptyText() {
        assertThat(new EntityReferenceProcessor().process("")).isEmpty();
    }
}
