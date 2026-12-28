/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.paging;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * The values of the shared pager {@code torg/paging/pager.jte} below a list (ADR-054).
 *
 * @param page        the shown page, starting at 1.
 * @param pages       the number of pages, at least 1.
 * @param firstUrl    the URL of the first page; {@code null} on the first page.
 * @param previousUrl the URL of the previous page; {@code null} on the first page.
 * @param nextUrl     the URL of the next page; {@code null} on the last page.
 * @param lastUrl     the URL of the last page; {@code null} on the last page.
 * @param links       the page numbers around the shown page and their URLs, in ascending order.
 */
public record PagerLinks(int page, int pages, String firstUrl, String previousUrl, String nextUrl, String lastUrl,
                         Map<Integer, String> links) {
    /** The number of page numbers on each side of the shown page. */
    public static final int WINDOW = 2;

    /**
     * @param current    the shown page, starting at 1.
     * @param totalPages the number of pages; less than 1 counts as 1.
     * @param urlOf      the URL of a page, starting at 1.
     * @return the values of the pager.
     */
    public static PagerLinks of(final int current, final int totalPages, final IntFunction<String> urlOf) {
        int pages = Math.max(totalPages, 1);
        Map<Integer, String> links = new LinkedHashMap<>();
        for (int number = Math.max(1, current - WINDOW); number <= Math.min(pages, current + WINDOW); number++) {
            links.put(number, urlOf.apply(number));
        }
        boolean first = current <= 1;
        boolean last = current >= pages;
        return new PagerLinks(current, pages, first ? null : urlOf.apply(1), first ? null : urlOf.apply(current - 1),
                last ? null : urlOf.apply(current + 1), last ? null : urlOf.apply(pages),
                Collections.unmodifiableMap(links));
    }
}
