/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The paging of a list.
 *
 * @param page        the current page, starting at 1.
 * @param pages       the number of pages, at least 1.
 * @param total       the number of found entries.
 * @param previousUrl the URL of the previous page; {@code null} on the first page.
 * @param nextUrl     the URL of the next page; {@code null} on the last page.
 */
public record Paging(int page, int pages, long total, String previousUrl, String nextUrl) {
    /**
     * @param page  the found page (zero based).
     * @param urlOf the URL of a page, starting at 1.
     * @return the paging.
     */
    public static Paging of(final de.paladinsinn.torg.dcis.application.port.Page<?> page,
                            final java.util.function.IntFunction<String> urlOf) {
        int pages = Math.max(page.totalPages(), 1);
        int current = page.page() + 1;
        return new Paging(current, pages, page.totalElements(),
                current > 1 ? urlOf.apply(current - 1) : null,
                current < pages ? urlOf.apply(current + 1) : null);
    }
}
