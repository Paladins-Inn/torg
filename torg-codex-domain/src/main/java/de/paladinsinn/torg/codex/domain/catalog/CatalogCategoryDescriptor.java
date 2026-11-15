/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Complete metadata descriptor of a single {@link CatalogArea}, driving generic tabular columns,
 * structured filter facets, and detail sections (FR-016).
 *
 * @param area                    the catalog area
 * @param entryClass              concrete domain record class
 * @param columns                 ordered tabular summary columns
 * @param facets                  structured filter facets enabled on the category table
 * @param detailSections          ordered detail view sections
 * @param directGroupingExtractor extracts normalized grouping keys directly present on an entry
 * @param <E>                     the catalog entry type
 */
public record CatalogCategoryDescriptor<E extends CatalogEntry>(
        CatalogArea area,
        Class<E> entryClass,
        List<ColumnDescriptor<E>> columns,
        List<FilterFacetDescriptor> facets,
        List<DetailSectionDescriptor<E>> detailSections,
        BiFunction<E, GroupingDimension, Set<String>> directGroupingExtractor) {

    public CatalogCategoryDescriptor {
        columns = List.copyOf(columns);
        facets = List.copyOf(facets);
        detailSections = List.copyOf(detailSections);
    }

    public Set<String> extractDirectGroupingKeys(final E entry, final GroupingDimension dimension) {
        if (dimension == GroupingDimension.CLEARANCE) {
            return entry.clearance().map(c -> Set.of(c.getFullName())).orElse(Set.of());
        }
        return directGroupingExtractor == null ? Set.of() : directGroupingExtractor.apply(entry, dimension);
    }
}
