/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * A grouping facet always has a grouping dimension, so the catalog adapters need no check for a missing one. A cosm
 * facet has none.
 */
class FilterFacetDescriptorDimensionTest {

    @Test
    void groupingFacetWithoutDimensionIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> FilterFacetDescriptor.grouping(null))
                .withMessage("A grouping facet needs a grouping dimension");
        assertThatNullPointerException()
                .isThrownBy(() -> new FilterFacetDescriptor(false, null))
                .withMessage("A grouping facet needs a grouping dimension");
    }

    @Test
    void cosmFacetNeedsNoDimension() {
        assertThat(new FilterFacetDescriptor(true, null).queryParam()).isEqualTo("cosm");
    }
}
