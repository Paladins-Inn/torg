/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.List;
import java.util.Map;

/**
 * Result of browsing a {@link CatalogArea} with {@link CatalogFilterCriteria}.
 *
 * @param area                      browsed catalog area
 * @param descriptor                metadata descriptor for the area
 * @param entries                   matching accessible entries with their resolved canonical slugs
 * @param totalAccessibleInCategory total accessible entries in this category before filtering
 * @param availableCosms            ordered cosm facet options (when Cosm facet is enabled)
 * @param availableFacets           ordered structured grouping facet options by dimension
 * @param appliedCriteria           normalized criteria applied to produce this result
 */
public record CatalogBrowseResult(
        CatalogArea area,
        CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
        List<ResolvedEntry> entries,
        int totalAccessibleInCategory,
        List<FacetOption> availableCosms,
        Map<GroupingDimension, List<FacetOption>> availableFacets,
        CatalogFilterCriteria appliedCriteria) {

    /**
     * Accessible entry paired with its collision-safe canonical slug within the area.
     *
     * @param entry         domain entry
     * @param canonicalSlug unique human-readable slug within the area
     */
    public record ResolvedEntry(CatalogEntry entry, String canonicalSlug) {
    }

    /**
     * Selectable structured filter option.
     *
     * @param key      normalized filter key
     * @param label    human-readable option label
     * @param selected whether currently active in {@link #appliedCriteria}
     */
    public record FacetOption(String key, String label, boolean selected) {
    }
}
