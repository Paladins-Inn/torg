/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.application.port.Page;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * The paging of a list, shown by the shared pager fragment {@code torg/paging/pager.jte} (ADR-054).
 *
 * @param page        the current page, starting at 1.
 * @param pages       the number of pages, at least 1.
 * @param total       the number of found entries.
 * @param firstUrl    the URL of the first page; {@code null} on the first page.
 * @param previousUrl the URL of the previous page; {@code null} on the first page.
 * @param nextUrl     the URL of the next page; {@code null} on the last page.
 * @param lastUrl     the URL of the last page; {@code null} on the last page.
 * @param links       the page numbers around the current page and their URLs, in ascending order.
 */
public record Paging(int page, int pages, long total, String firstUrl, String previousUrl, String nextUrl,
                     String lastUrl, Map<Integer, String> links) {
    /** The number of page numbers shown on each side of the current page. */
    public static final int WINDOW = 2;

    /**
     * @param page  the found page (zero based).
     * @param urlOf the URL of a page, starting at 1.
     * @return the paging.
     */
    public static Paging of(final Page<?> page, final IntFunction<String> urlOf) {
        return of(page.page() + 1, page.totalPages(), page.totalElements(), urlOf);
    }

    /**
     * @param current    the current page, starting at 1.
     * @param totalPages the number of pages; less than 1 counts as 1.
     * @param total      the number of found entries.
     * @param urlOf      the URL of a page, starting at 1.
     * @return the paging.
     */
    public static Paging of(final int current, final int totalPages, final long total,
                            final IntFunction<String> urlOf) {
        int pages = Math.max(totalPages, 1);
        Map<Integer, String> links = new LinkedHashMap<>();
        for (int number = Math.max(1, current - WINDOW); number <= Math.min(pages, current + WINDOW); number++) {
            links.put(number, urlOf.apply(number));
        }
        boolean first = current <= 1;
        boolean last = current >= pages;
        return new Paging(current, pages, total,
                first ? null : urlOf.apply(1),
                first ? null : urlOf.apply(current - 1),
                last ? null : urlOf.apply(current + 1),
                last ? null : urlOf.apply(pages),
                Collections.unmodifiableMap(links));
    }
}
