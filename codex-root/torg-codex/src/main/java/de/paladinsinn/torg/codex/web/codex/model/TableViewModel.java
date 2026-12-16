/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.model.HomeViewModel.PublicationCard;

import java.util.List;

/**
 * Complete view model for both full-page category tables ({@code codex/pages/category.jte}) and
 * htmx partial table updates ({@code codex/fragments/categoryResultsPartial.jte}, which wraps
 * {@code codex/fragments/categoryResults.jte}). The publication overview renders
 * {@link #publicationCards()} as tiles instead of the table.
 *
 * @param nav                  shared global navigation model
 * @param area                 browsed catalog area
 * @param filterPanel          filter form state and facet options
 * @param headers              table column headers with sort URLs
 * @param rows                 accessible table rows of the shown page
 * @param matchingCount         count of entries matching current criteria (all pages)
 * @param totalAccessibleCount  count of accessible entries in this category before filtering
 * @param publicationFilter     active publication filter display state (nullable when none)
 * @param publicationCards      publication tiles of the shown page replacing the table in the publication overview
 *                              (empty otherwise)
 * @param pagination            pagination bar ({@code null} when all matching entries are shown without one)
 * @param basePath              path of the page that shows the table, used by the filter, sort, page, and reset
 *                              links: the canonical category path, or the canonical detail path of a list whose
 *                              detail page shows its members; {@code null} means the canonical category path
 */
public record TableViewModel(
        NavContextViewModel nav,
        CatalogArea area,
        FilterPanelViewModel filterPanel,
        List<ColumnHeaderViewModel> headers,
        List<TableRowViewModel> rows,
        int matchingCount,
        int totalAccessibleCount,
        PublicationFilterStatus publicationFilter,
        List<PublicationCard> publicationCards,
        PaginationViewModel pagination,
        String basePath) {

    public TableViewModel {
        publicationCards = publicationCards == null ? List.of() : List.copyOf(publicationCards);
        basePath = basePath == null ? area.canonicalPath() : basePath;
    }

    /** Creates a table that shows all matching entries without a pagination bar. */
    public TableViewModel(
            final NavContextViewModel nav,
            final CatalogArea area,
            final FilterPanelViewModel filterPanel,
            final List<ColumnHeaderViewModel> headers,
            final List<TableRowViewModel> rows,
            final int matchingCount,
            final int totalAccessibleCount,
            final PublicationFilterStatus publicationFilter,
            final List<PublicationCard> publicationCards) {
        this(nav, area, filterPanel, headers, rows, matchingCount, totalAccessibleCount, publicationFilter,
                publicationCards, null, null);
    }

    /**
     * Active publication filter status shown in the category results header.
     *
     * @param displayName resolved publication name when available (nullable when unavailable)
     * @param unavailable {@code true} when the requested publication is unknown or invalid
     */
    public record PublicationFilterStatus(String displayName, boolean unavailable) {
    }

    /**
     * Column header view model supporting htmx/bookmarkable column sorting.
     *
     * @param key        column key
     * @param label      display header
     * @param sortable   whether clicking sorts by this column
     * @param activeSort whether currently sorted by this column
     * @param ascending  whether current sort is ascending
     * @param sortUrl    bookmarkable URL toggling/activating sort on this column
     */
    public record ColumnHeaderViewModel(
            String key,
            String label,
            boolean sortable,
            boolean activeSort,
            boolean ascending,
            String sortUrl) {
    }
}
