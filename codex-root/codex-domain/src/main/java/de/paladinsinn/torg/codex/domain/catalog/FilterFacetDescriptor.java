/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import java.util.Objects;

/**
 * Declares a structured filter facet enabled for a {@link CatalogArea} table view (FR-004, FR-016).
 *
 * @param cosmFacet {@code true} when this facet filters by Cosm slug; {@code false} for a {@link GroupingDimension}
 * @param dimension the grouping dimension when {@code cosmFacet} is {@code false}; {@code null} for Cosm
 */
public record FilterFacetDescriptor(boolean cosmFacet, GroupingDimension dimension) {

    /**
     * @throws NullPointerException if a grouping facet has no dimension
     */
    public FilterFacetDescriptor {
        if (!cosmFacet) {
            Objects.requireNonNull(dimension, "A grouping facet needs a grouping dimension");
        }
    }

    public static FilterFacetDescriptor cosm() {
        return new FilterFacetDescriptor(true, null);
    }

    public static FilterFacetDescriptor grouping(final GroupingDimension dimension) {
        return new FilterFacetDescriptor(false, dimension);
    }

    public String queryParam() {
        return cosmFacet ? "cosm" : dimension.getQueryParam();
    }

    public String label() {
        return cosmFacet ? "Cosm" : dimension.getDisplayName();
    }
}
