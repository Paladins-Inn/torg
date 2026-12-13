/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.markup.EntityType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogAreaTest {

    @Test
    void coversAllEighteenAreasWithFourteenProductBoundAndFourPublicReferenceShapedAreas() {
        assertThat(CatalogArea.values()).hasSize(18);
        assertThat(CatalogArea.values()).filteredOn(CatalogArea::isProductBound).hasSize(14);
        assertThat(CatalogArea.values()).filteredOn(area -> !area.isProductBound())
                .containsExactlyInAnyOrder(
                        CatalogArea.PUBLICATION, CatalogArea.ARTICLE, CatalogArea.TAG, CatalogArea.DECK);
    }

    @Test
    void mapsEveryEntityTypeBijectivelyAndAlignsWithEntityReferenceUrls() {
        for (EntityType type : EntityType.values()) {
            CatalogArea area = CatalogArea.fromEntityType(type);
            assertThat(area.productBoundType()).contains(type);
            assertThat(type.urlSegment()).isEqualTo(area.canonicalPath() + "/");
        }
    }

    @Test
    void resolvesCanonicalPathsAndPerkGroupAlias() {
        assertThat(CatalogArea.fromPathSegment("perks")).contains(CatalogArea.PERK);
        assertThat(CatalogArea.fromPathSegment("groups")).contains(CatalogArea.PERK_GROUP);
        assertThat(CatalogArea.fromPathSegment("perk-groups")).contains(CatalogArea.PERK_GROUP);
        assertThat(CatalogArea.PERK_GROUP.isAliasPath("perk-groups")).isTrue();
        assertThat(CatalogArea.PERK_GROUP.isAliasPath("groups")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "ADMIN", "api", "login", "logout", "webjars", "themes", "actuator",
            "icons", "img", "covers", "favicon", "gated", "", "   "})
    void rejectsReservedAndUnknownPathSegments(String segment) {
        assertThat(CatalogArea.fromPathSegment(segment)).isEmpty();
        assertThat(CatalogArea.fromPathSegment(null)).isEmpty();
    }

    @Test
    void exposesGroupingAndOutcomeMetadata() {
        assertThat(GroupingDimension.values()).hasSize(9);
        assertThat(DetailAccessOutcome.values())
                .extracting(DetailAccessOutcome::getTag)
                .containsExactly("drm-granted", "public-reference", "teaser", "not-found");
        assertThat(NavigationSection.values()).allSatisfy(section ->
                assertThat(CatalogArea.bySection(section)).isNotEmpty());
    }
}
