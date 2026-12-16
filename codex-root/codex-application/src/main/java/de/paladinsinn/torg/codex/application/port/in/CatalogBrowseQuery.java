/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.util.Optional;

/**
 * Driving port for generic 17-area catalog browsing, filtering, and detail lookup (FR-016).
 */
public interface CatalogBrowseQuery {

    CatalogBrowseResult browse(CatalogArea area, CatalogFilterCriteria criteria);

    CatalogDetailResult findDetail(CatalogArea area, String slugOrId);

    /**
     * Returns the browse result of {@code listArea.memberArea()}, restricted to the members of one list, for
     * example the spells of a spell list or the perks of a perk group.
     *
     * <p>The list is looked up among the lists the caller may read. Members are only entries of the member area that
     * the caller may read; both are read through {@link RestrictedCatalogQuery} (ADR-019). The list restriction
     * replaces every value of {@code listArea.selfGroupingDimension()} in {@code criteria}, so a caller can neither
     * widen nor change the list. The other criteria (search, sorting, facets, tags, and publication) apply as in
     * {@link #browse(CatalogArea, CatalogFilterCriteria)}.
     *
     * <p>The result differs from {@link #browse(CatalogArea, CatalogFilterCriteria)} in these points:
     * <ul>
     *     <li>{@code totalAccessibleInCategory} counts the members of the list that the caller may read, before
     *     search, facets, and tags.</li>
     *     <li>The facet, cosm, and tag options come only from these members, so no option leads to an empty
     *     table.</li>
     *     <li>Neither {@code availableFacets} nor {@code appliedCriteria} contain the fixed dimension
     *     {@code listArea.selfGroupingDimension()}.</li>
     * </ul>
     *
     * <p>The method records no usage: no category, cosm, grouping, or detail access. The caller counts the view of
     * the list itself, for example through {@link #findDetail(CatalogArea, String)}.
     *
     * @param listArea a list area, that is an area with a {@link CatalogArea#memberArea()}
     * @param listKey  the list: its canonical slug among the lists the caller may read (the slug of its detail page)
     *                 or its UUID; the key is normalised, so a plain slug matches as well
     * @param criteria the filter, search, and sort criteria; {@code null} means no criteria
     * @return the members of the list, or {@link Optional#empty()} when the list is unknown or the caller may not
     *         read it
     * @throws IllegalArgumentException when {@code listArea} has no member area
     */
    Optional<CatalogBrowseResult> browseMembers(CatalogArea listArea, String listKey, CatalogFilterCriteria criteria);
}
