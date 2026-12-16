/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the mapping of the list areas to the areas of their members ({@link CatalogArea#memberArea()}).
 */
class CatalogAreaMemberAreaTest {

    private static final Map<CatalogArea, CatalogArea> MEMBER_AREAS = Map.of(
            CatalogArea.SPELL_LIST, CatalogArea.SPELL,
            CatalogArea.MIRACLE_LIST, CatalogArea.MIRACLE,
            CatalogArea.POWER_LIST, CatalogArea.POWER,
            CatalogArea.PERK_GROUP, CatalogArea.PERK);

    @ParameterizedTest
    @EnumSource(CatalogArea.class)
    void listAreasNameTheAreaOfTheirMembersAndAllOtherAreasNone(final CatalogArea area) {
        assertThat(area.memberArea()).isEqualTo(Optional.ofNullable(MEMBER_AREAS.get(area)));
    }

    @Test
    void everyListAreaFiltersItsMembersByItsOwnGroupingDimension() {
        assertThat(CatalogArea.SPELL_LIST.selfGroupingDimension()).contains(GroupingDimension.SPELL_LIST);
        assertThat(CatalogArea.MIRACLE_LIST.selfGroupingDimension()).contains(GroupingDimension.MIRACLE_LIST);
        assertThat(CatalogArea.POWER_LIST.selfGroupingDimension()).contains(GroupingDimension.POWER_LIST);
        assertThat(CatalogArea.PERK_GROUP.selfGroupingDimension()).contains(GroupingDimension.PERK_GROUP);
    }

    @Test
    void tagsGroupEntriesButHaveNoMemberArea() {
        assertThat(CatalogArea.TAG.selfGroupingDimension()).contains(GroupingDimension.TAG);
        assertThat(CatalogArea.TAG.memberArea()).isEmpty();
    }
}
