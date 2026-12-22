/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Immutable filter, search, and sort criteria for browsing a catalog category (FR-004, FR-016).
 *
 * @param query       optional free-text substring search on entry name
 * @param cosms       requested cosm filter values
 * @param groupings   requested structured facet filter values by {@link GroupingDimension}
 * @param sortKey     column sort key (defaults to {@code "name"})
 * @param direction   sort direction (defaults to {@link SortDirection#ASC})
 * @param publication optional publication filter state
 * @param tags        requested tag filter values: canonical tag slugs (ADR-035)
 */
public record CatalogFilterCriteria(
        String query,
        Set<String> cosms,
        Map<GroupingDimension, Set<String>> groupings,
        String sortKey,
        SortDirection direction,
        PublicationFilter publication,
        Set<String> tags) {

    /**
     * Requested publication filter state distinguishing omission, a valid UUID, and invalid syntax.
     */
    public sealed interface PublicationFilter
            permits PublicationFilter.None, PublicationFilter.ByUuid, PublicationFilter.Invalid {

        record None() implements PublicationFilter {
        }

        record ByUuid(UUID publicationId) implements PublicationFilter {
            public ByUuid {
                Objects.requireNonNull(publicationId, "publicationId must not be null");
            }
        }

        record Invalid() implements PublicationFilter {
        }
    }

    /**
     * Table sort direction.
     */
    public enum SortDirection {
        ASC,
        DESC;

        public static SortDirection fromParam(final String raw) {
            return "desc".equalsIgnoreCase(raw == null ? "" : raw.trim()) ? DESC : ASC;
        }

        public String paramValue() {
            return name().toLowerCase(Locale.ROOT);
        }

        public SortDirection toggled() {
            return this == ASC ? DESC : ASC;
        }
    }

    public CatalogFilterCriteria {
        query = query == null ? "" : query.trim();
        cosms = normalizeSet(cosms);
        Map<GroupingDimension, Set<String>> normalizedGroupings = new EnumMap<>(GroupingDimension.class);
        if (groupings != null) {
            groupings.forEach((dim, vals) -> {
                if (dim != null) {
                    Set<String> clean = normalizeSet(vals);
                    if (!clean.isEmpty()) {
                        normalizedGroupings.put(dim, clean);
                    }
                }
            });
        }
        groupings = Map.copyOf(normalizedGroupings);
        sortKey = sortKey == null || sortKey.isBlank() ? "name" : sortKey.trim();
        direction = direction == null ? SortDirection.ASC : direction;
        publication = publication == null ? new PublicationFilter.None() : publication;
        tags = normalizeSet(tags);
    }

    // Explicit constructor: this record overload supplies no tag filter as default.
    public CatalogFilterCriteria(
            final String query,
            final Set<String> cosms,
            final Map<GroupingDimension, Set<String>> groupings,
            final String sortKey,
            final SortDirection direction,
            final PublicationFilter publication) {
        this(query, cosms, groupings, sortKey, direction, publication, Set.of());
    }

    // Explicit constructor: this record overload supplies no publication filter as default.
    public CatalogFilterCriteria(
            final String query,
            final Set<String> cosms,
            final Map<GroupingDimension, Set<String>> groupings,
            final String sortKey,
            final SortDirection direction) {
        this(query, cosms, groupings, sortKey, direction, new PublicationFilter.None());
    }

    public static CatalogFilterCriteria empty() {
        return new CatalogFilterCriteria("", Set.of(), Map.of(), "name", SortDirection.ASC);
    }

    public boolean hasActiveFilters() {
        return !query.isEmpty()
                || !cosms.isEmpty()
                || !groupings.isEmpty()
                || !tags.isEmpty()
                || !(publication instanceof PublicationFilter.None);
    }

    private static Set<String> normalizeSet(final Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        return values.stream()
                .filter(Objects::nonNull)
                .map(CatalogSlugs::normalize)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
