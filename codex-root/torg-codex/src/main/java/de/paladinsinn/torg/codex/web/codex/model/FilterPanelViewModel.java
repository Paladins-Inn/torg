/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;

import java.util.List;

/**
 * View model for the htmx-driven structured filter panel on a category table page (FR-004).
 *
 * @param actionPath       canonical category path (e.g. {@code /perks})
 * @param searchQuery      current free-text search string
 * @param cosms            cosm facet options (empty when Cosm facet is not applicable)
 * @param groupingFacets   ordered grouping facet groups
 * @param sortKey              active sort column key
 * @param sortDir              active sort direction parameter ({@code asc} or {@code desc})
 * @param hasActiveFilters     whether any filter or search criterion is currently active
 * @param publicationParam     safe {@code publication} query token (lowercase UUID, {@code ""}, or {@code null})
 * @param clearPublicationUrl  full-page URL removing only {@code publication} (nullable when none)
 * @param tags                 tag facet options
 * @param activeFacetCount     number of selected cosm, grouping facet and tag options; the search text and the
 *                             publication filter do not count
 */
public record FilterPanelViewModel(
        String actionPath,
        String searchQuery,
        List<FacetOption> cosms,
        List<GroupingFacetGroup> groupingFacets,
        String sortKey,
        String sortDir,
        boolean hasActiveFilters,
        String publicationParam,
        String clearPublicationUrl,
        List<FacetOption> tags,
        int activeFacetCount) {

    public FilterPanelViewModel {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    /**
     * Creates the panel and derives {@link #activeFacetCount()} from the selected options.
     */
    public FilterPanelViewModel(
            final String actionPath,
            final String searchQuery,
            final List<FacetOption> cosms,
            final List<GroupingFacetGroup> groupingFacets,
            final String sortKey,
            final String sortDir,
            final boolean hasActiveFilters,
            final String publicationParam,
            final String clearPublicationUrl,
            final List<FacetOption> tags) {
        this(actionPath, searchQuery, cosms, groupingFacets, sortKey, sortDir, hasActiveFilters, publicationParam,
                clearPublicationUrl, tags, countSelected(cosms, groupingFacets, tags));
    }

    public FilterPanelViewModel(
            final String actionPath,
            final String searchQuery,
            final List<FacetOption> cosms,
            final List<GroupingFacetGroup> groupingFacets,
            final String sortKey,
            final String sortDir,
            final boolean hasActiveFilters) {
        this(actionPath, searchQuery, cosms, groupingFacets, sortKey, sortDir, hasActiveFilters, null, null,
                List.of());
    }

    /**
     * Counts the selected options of the facets that the collapsible part of the panel shows.
     *
     * @param cosms          cosm facet options (nullable)
     * @param groupingFacets grouping facet groups (nullable)
     * @param tags           tag facet options (nullable)
     * @return the number of selected cosm, grouping facet and tag options
     */
    public static int countSelected(
            final List<FacetOption> cosms,
            final List<GroupingFacetGroup> groupingFacets,
            final List<FacetOption> tags) {
        int count = countSelected(cosms) + countSelected(tags);
        if (groupingFacets != null) {
            for (GroupingFacetGroup group : groupingFacets) {
                count += countSelected(group.options());
            }
        }
        return count;
    }

    private static int countSelected(final List<FacetOption> options) {
        return options == null ? 0 : (int) options.stream().filter(FacetOption::selected).count();
    }

    /**
     * Tells whether the panel has facets to show in its collapsible part.
     *
     * @return {@code true} when at least one cosm, grouping facet or tag option exists
     */
    public boolean hasFacets() {
        return (cosms != null && !cosms.isEmpty())
                || (groupingFacets != null && !groupingFacets.isEmpty())
                || !tags.isEmpty();
    }

    /**
     * A single structured grouping facet control group.
     *
     * @param dimension  grouping dimension
     * @param queryParam URL query parameter name
     * @param label      display heading
     * @param options    selectable facet options
     */
    public record GroupingFacetGroup(
            GroupingDimension dimension,
            String queryParam,
            String label,
            List<FacetOption> options) {
    }
}
