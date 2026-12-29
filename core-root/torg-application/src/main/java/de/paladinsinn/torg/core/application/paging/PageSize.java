/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.paging;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A page size that a reader selects for a list with pages (ADR-054): a number of entries or all of them.
 *
 * @param value the value of the parameter {@value #PARAMETER}, one of {@link #VALUES}.
 */
public record PageSize(String value) {
    /** The request parameter with the page size. */
    public static final String PARAMETER = "size";
    /** The session attribute that keeps the {@link #value()} for all lists of an application. */
    public static final String SESSION_ATTRIBUTE = "torg.pageSize";
    /** The value for all entries. */
    public static final String ALL = "all";
    /** The selectable values in the order of the selector. */
    public static final List<String> VALUES = List.of("10", "25", "50", "75", "100", "150", ALL);
    /** The largest page that a database cuts; {@link #ALL} shows as many entries. */
    public static final int MAX_LIMIT = 500;
    /** The page size of a list without a choice. */
    public static final PageSize LIST = new PageSize("25");
    /** The page size of a history without a choice. */
    public static final PageSize HISTORY = new PageSize("10");

    private static final int SMALLEST = 10;

    /**
     * Checks the value.
     */
    public PageSize {
        // List.of(...).contains(null) throws, so null is checked first.
        if (value == null || !VALUES.contains(value)) {
            throw new IllegalArgumentException("Unknown page size: " + value);
        }
    }

    /**
     * @param raw the value of a request parameter or of the session; may be {@code null}.
     * @return the page size; empty if the value is not selectable.
     */
    public static Optional<PageSize> of(final String raw) {
        String normalized = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        return VALUES.contains(normalized) ? Optional.of(new PageSize(normalized)) : Optional.empty();
    }

    /**
     * @param limit the largest number of entries of a page.
     * @return the page size with this {@link #limit()}; empty if no page size has it.
     */
    public static Optional<PageSize> ofLimit(final int limit) {
        return VALUES.stream().map(PageSize::new).filter(size -> size.limit() == limit).findFirst();
    }

    /**
     * @param requested the value of the request parameter; may be {@code null}.
     * @param stored    the value of the session; may be {@code null}.
     * @param fallback  the page size without a choice.
     * @return the requested page size, else the stored one, else the fallback.
     */
    public static PageSize resolve(final String requested, final String stored, final PageSize fallback) {
        return of(requested).or(() -> of(stored)).orElse(fallback);
    }

    /**
     * @param total the number of all found entries.
     * @return whether the choice of a page size makes a difference for the list.
     */
    public static boolean isSelectable(final long total) {
        return total > SMALLEST;
    }

    /**
     * @return whether the page shows all entries.
     */
    public boolean isAll() {
        return ALL.equals(value);
    }

    /**
     * @return the largest number of entries of a page that a database cuts.
     */
    public int limit() {
        return isAll() ? MAX_LIMIT : Integer.parseInt(value);
    }
}
