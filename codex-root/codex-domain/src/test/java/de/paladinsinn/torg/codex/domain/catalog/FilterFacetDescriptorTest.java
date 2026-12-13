/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies query parameters and labels of {@link FilterFacetDescriptor}.
 */
class FilterFacetDescriptorTest {

    @Test
    void cosmFacetUsesFixedParameterAndLabel() {
        FilterFacetDescriptor facet = FilterFacetDescriptor.cosm();

        assertThat(facet.cosmFacet()).isTrue();
        assertThat(facet.dimension()).isNull();
        assertThat(facet.queryParam()).isEqualTo("cosm");
        assertThat(facet.label()).isEqualTo("Cosm");
    }

    @Test
    void groupingFacetDelegatesToItsDimension() {
        FilterFacetDescriptor facet = FilterFacetDescriptor.grouping(GroupingDimension.PERK_GROUP);

        assertThat(facet.cosmFacet()).isFalse();
        assertThat(facet.dimension()).isEqualTo(GroupingDimension.PERK_GROUP);
        assertThat(facet.queryParam()).isEqualTo("group");
        assertThat(facet.label()).isEqualTo("Perk Group");
    }
}
