/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies tag lookup and display-name conversion of {@link EntityType}.
 */
class EntityTypeTest {

    @Test
    void resolvesTagsAndExposesUrlSegments() {
        assertThat(EntityType.fromTag("spell-list")).contains(EntityType.SPELL_LIST);
        assertThat(EntityType.fromTag("dragon")).isEmpty();
        assertThat(EntityType.SPELL_LIST.tag()).isEqualTo("spell-list");
        assertThat(EntityType.SPELL_LIST.urlSegment()).isEqualTo("/spell-lists/");
    }

    @Test
    void capitalizesEachHyphenSeparatedPart() {
        assertThat(EntityType.toDisplayName("ace-pilot")).isEqualTo("Ace Pilot");
        assertThat(EntityType.toDisplayName("a-b")).isEqualTo("A B");
    }

    @Test
    void keepsSpacingForEmptyPartsBetweenDoubleHyphens() {
        assertThat(EntityType.toDisplayName("fire--ball")).isEqualTo("Fire  Ball");
    }
}
