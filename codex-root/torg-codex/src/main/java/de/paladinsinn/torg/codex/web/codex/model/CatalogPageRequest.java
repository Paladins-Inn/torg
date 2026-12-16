/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import java.util.List;

/**
 * Requested page of a catalog table (ADR-021). A table with more than {@link #THRESHOLD} matching entries shows one
 * page of {@link #size()} entries; smaller tables show all entries.
 *
 * @param page         requested page, starting at {@code 1}; values below {@code 1} become {@code 1}
 * @param size         page size, one of {@link #SIZES}; any other value becomes {@link #DEFAULT_SIZE}
 * @param explicitSize the size comes from the {@code size} parameter of the request, so page links repeat it
 */
public record CatalogPageRequest(int page, String size, boolean explicitSize) {

    /** Tables with this number of matching entries or fewer are not paginated. */
    public static final int THRESHOLD = 250;

    /** Page size that shows all matching entries on one page. */
    public static final String ALL = "all";

    /** Page size without a choice of the reader. */
    public static final String DEFAULT_SIZE = "100";

    /** Selectable page sizes in the order of the selector. */
    public static final List<String> SIZES = List.of("50", DEFAULT_SIZE, "250", "500", "1000", ALL);

    /** First page with the default size. */
    public static final CatalogPageRequest DEFAULT = new CatalogPageRequest(1, DEFAULT_SIZE, false);

    public CatalogPageRequest {
        page = Math.max(1, page);
        if (!isValidSize(size)) {
            size = DEFAULT_SIZE;
            explicitSize = false;
        }
    }

    /**
     * Tells whether a value is one of the selectable page sizes.
     *
     * @param size candidate value (nullable)
     * @return {@code true} for an element of {@link #SIZES}
     */
    public static boolean isValidSize(final String size) {
        // List.of(...).contains(null) throws, so null is checked first.
        return size != null && SIZES.contains(size);
    }

    /**
     * Number of entries on one page.
     *
     * @param matching number of matching entries
     * @return the page size, or {@code matching} for {@link #ALL}
     */
    public int limit(final int matching) {
        return ALL.equals(size) ? matching : Integer.parseInt(size);
    }
}
