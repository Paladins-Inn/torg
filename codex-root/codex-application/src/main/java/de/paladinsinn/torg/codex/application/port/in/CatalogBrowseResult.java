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
import java.util.Objects;
import java.util.UUID;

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
 * @param publicationSelection      resolved publication selection state for this browse result
 * @param availableTags             ordered tag facet options of the tags on the accessible entries (ADR-035)
 */
public record CatalogBrowseResult(
        CatalogArea area,
        CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
        List<ResolvedEntry> entries,
        int totalAccessibleInCategory,
        List<FacetOption> availableCosms,
        Map<GroupingDimension, List<FacetOption>> availableFacets,
        CatalogFilterCriteria appliedCriteria,
        PublicationSelection publicationSelection,
        List<FacetOption> availableTags) {

    public CatalogBrowseResult {
        publicationSelection = publicationSelection == null
                ? new PublicationSelection.None()
                : publicationSelection;
        availableTags = availableTags == null ? List.of() : List.copyOf(availableTags);
    }

    // Explicit constructor: this record overload supplies no tags as default.
    public CatalogBrowseResult(
            final CatalogArea area,
            final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
            final List<ResolvedEntry> entries,
            final int totalAccessibleInCategory,
            final List<FacetOption> availableCosms,
            final Map<GroupingDimension, List<FacetOption>> availableFacets,
            final CatalogFilterCriteria appliedCriteria,
            final PublicationSelection publicationSelection) {
        this(area, descriptor, entries, totalAccessibleInCategory, availableCosms, availableFacets,
                appliedCriteria, publicationSelection, List.of());
    }

    // Explicit constructor: this record overload supplies no publication selection as default.
    public CatalogBrowseResult(
            final CatalogArea area,
            final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
            final List<ResolvedEntry> entries,
            final int totalAccessibleInCategory,
            final List<FacetOption> availableCosms,
            final Map<GroupingDimension, List<FacetOption>> availableFacets,
            final CatalogFilterCriteria appliedCriteria) {
        this(area, descriptor, entries, totalAccessibleInCategory, availableCosms, availableFacets,
                appliedCriteria, new PublicationSelection.None());
    }

    /**
     * Resolved publication filter selection for a browsed category.
     */
    public sealed interface PublicationSelection
            permits PublicationSelection.None, PublicationSelection.Selected, PublicationSelection.Unavailable {

        record None() implements PublicationSelection {
        }

        record Selected(UUID publicationId, String displayName) implements PublicationSelection {
            public Selected {
                Objects.requireNonNull(publicationId, "publicationId must not be null");
                displayName = displayName == null ? "" : displayName;
            }
        }

        record Unavailable() implements PublicationSelection {
        }
    }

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
