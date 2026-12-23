/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.SortDirection;
import de.paladinsinn.torg.codex.domain.catalog.*;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Shared helpers of the reader catalog controllers ({@link CodexCategoryController}, {@link CodexEntryDetailController}).
 */
final class CatalogPages {

    static final String NOT_FOUND_VIEW = "codex/pages/notFound";

    private static final String CATALOG_RESULTS_TARGET = "catalog-results";
    private static final Pattern HYPHENATED_UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private CatalogPages() {
    }

    /**
     * Resolves the catalog area of a request routed by {@link CatalogRouteRegistrar}: the first path segment is
     * always a registered slug or alias.
     *
     * @param request the routed request
     * @return the first path segment below the context path
     */
    static String categorySegment(final HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)
                ? uri.substring(contextPath.length())
                : uri;
        String withoutLeadingSlash = path.startsWith("/") ? path.substring(1) : path;
        int end = withoutLeadingSlash.indexOf('/');
        return end < 0 ? withoutLeadingSlash : withoutLeadingSlash.substring(0, end);
    }

    static String renderNotFound(
            final CodexViewMapper viewMapper,
            final CatalogArea activeArea,
            final Authentication authentication,
            final HttpServletResponse response,
            final Model model,
            final String title,
            final String message) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        model.addAttribute("model", viewMapper.toNotFoundViewModel(activeArea, title, message, authentication));
        return NOT_FOUND_VIEW;
    }

    /**
     * Whether a request is an htmx request for the results of a catalog table. htmx names the target in
     * {@code HX-Target} as {@code <tag>#<id>}, for example {@code div#catalog-results}; the bare id counts as well. A
     * history restore targets {@code body} and so gets the full page.
     *
     * @param request the current request
     * @return {@code true} for an htmx request that targets {@code #catalog-results}
     */
    static boolean isPartialResultsRequest(final HttpServletRequest request) {
        return "true".equalsIgnoreCase(request.getHeader("HX-Request"))
                && CATALOG_RESULTS_TARGET.equals(targetId(request.getHeader("HX-Target")));
    }

    private static String targetId(final String target) {
        if (target == null) {
            return null;
        }
        int hash = target.indexOf('#');
        return hash < 0 ? target : target.substring(hash + 1);
    }

    static CatalogFilterCriteria parseCriteria(
            final CatalogArea area,
            final MultiValueMap<String, String> params) {
        String q = firstOrEmpty(params, "q");
        Set<String> cosms = nonBlankValues(params.get("cosm"));

        CatalogCategoryDescriptor<?> descriptor = CatalogCategoryRegistry.forArea(area);
        Map<GroupingDimension, Set<String>> groupings = new EnumMap<>(GroupingDimension.class);
        for (FilterFacetDescriptor facet : descriptor.facets()) {
            if (!facet.cosmFacet()) {
                GroupingDimension dim = facet.dimension();
                Set<String> values = nonBlankValues(params.get(dim.getQueryParam()));
                if (!values.isEmpty()) {
                    groupings.put(dim, values);
                }
            }
        }

        String sort = firstOrEmpty(params, "sort");
        SortDirection dir = SortDirection.fromParam(firstOrEmpty(params, "dir"));
        PublicationFilter publication = parsePublicationFilter(area, params.get("publication"));
        return new CatalogFilterCriteria(q, cosms, groupings, sort, dir, publication,
                nonBlankValues(params.get("tag")));
    }

    private static PublicationFilter parsePublicationFilter(
            final CatalogArea area,
            final List<String> rawValues) {
        if (!area.isProductBound() || rawValues == null || rawValues.isEmpty()) {
            return new PublicationFilter.None();
        }
        if (rawValues.size() != 1 || rawValues.getFirst() == null) {
            return new PublicationFilter.Invalid();
        }
        String trimmed = rawValues.getFirst().trim();
        if (!HYPHENATED_UUID_PATTERN.matcher(trimmed).matches()) {
            return new PublicationFilter.Invalid();
        }
        return new PublicationFilter.ByUuid(UUID.fromString(trimmed));
    }

    private static String firstOrEmpty(final MultiValueMap<String, String> params, final String key) {
        String value = params.getFirst(key);
        return value == null ? "" : value;
    }

    private static Set<String> nonBlankValues(final List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String item : raw) {
            if (item != null && !item.isBlank()) {
                cleaned.add(item.trim());
            }
        }
        return cleaned.isEmpty() ? Set.of() : Set.copyOf(cleaned);
    }
}
