/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers the presentation accessors, detail paths and alias handling of {@link CatalogArea}.
 */
class CatalogAreaCoverageTest {

    @Test
    void exposesPathAndPresentationMetadataOfPerkGroups() {
        CatalogArea area = CatalogArea.PERK_GROUP;

        assertThat(area.slug()).isEqualTo("groups");
        assertThat(area.aliases()).containsExactly("perk-groups");
        assertThat(area.singularTag()).isEqualTo("group");
        assertThat(area.displayName()).isEqualTo("Perk Groups");
        assertThat(area.singularName()).isEqualTo("Perk Group");
        assertThat(area.description()).isEqualTo("Perk categories and group rules governing perk selection.");
        assertThat(area.section()).isEqualTo(NavigationSection.STORM_KNIGHTS);
        assertThat(area.icon()).isEqualTo("bi-collection");
        assertThat(area.selfGroupingDimension()).contains(GroupingDimension.PERK_GROUP);
        assertThat(area.detailPath("prowess")).isEqualTo("/groups/prowess");
    }

    @Test
    void exposesPathAndPresentationMetadataOfDecks() {
        CatalogArea area = CatalogArea.DECK;

        assertThat(area.slug()).isEqualTo("decks");
        assertThat(area.aliases()).isEqualTo(Set.of());
        assertThat(area.singularTag()).isEqualTo("deck");
        assertThat(area.displayName()).isEqualTo("Card Decks");
        assertThat(area.singularName()).isEqualTo("Card Deck");
        assertThat(area.section()).isEqualTo(NavigationSection.GAME_MASTER);
        assertThat(area.icon()).isEqualTo("bi-collection-fill");
        assertThat(area.selfGroupingDimension()).isEmpty();
        assertThat(area.detailPath("aysle-cosm")).isEqualTo("/decks/aysle-cosm");
    }

    @Test
    void aliasDetectionIgnoresNullAndNormalizesCaseAndWhitespace() {
        assertThat(CatalogArea.PERK_GROUP.isAliasPath(null)).isFalse();
        assertThat(CatalogArea.PERK_GROUP.isAliasPath("  Perk-Groups ")).isTrue();
        assertThat(CatalogArea.RACE.isAliasPath("perk-groups")).isFalse();
    }

    @Test
    void rejectsAMissingEntityType() {
        assertThatThrownBy(() -> CatalogArea.fromEntityType(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unmapped EntityType: null");
    }
}
