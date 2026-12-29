/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import de.paladinsinn.torg.core.application.paging.PageSizeSelector;

import java.util.function.IntFunction;

/**
 * The paging of a history, the newest entries on the first page.
 *
 * @param page   the page, starting at 1.
 * @param pages  the number of pages, at least 1.
 * @param first  the URL of the first page; {@code null} on the first page.
 * @param newer  the URL of the page before; {@code null} on the first page.
 * @param older  the URL of the page after; {@code null} on the last page.
 * @param last   the URL of the last page; {@code null} on the last page.
 * @param sizes  the selector of the page size (ADR-054); {@code null} for a fixed page size.
 */
public record HistoryPaging(int page, int pages, String first, String newer, String older, String last,
                            PageSizeSelector sizes) {
    /**
     * The paging of a history with a fixed page size.
     *
     * @param page  the page, starting at 1.
     * @param pages the number of pages, at least 1.
     * @param first the URL of the first page; {@code null} on the first page.
     * @param newer the URL of the page before; {@code null} on the first page.
     * @param older the URL of the page after; {@code null} on the last page.
     * @param last  the URL of the last page; {@code null} on the last page.
     */
    public HistoryPaging(final int page, final int pages, final String first, final String newer, final String older,
                         final String last) {
        this(page, pages, first, newer, older, last, null);
    }

    /**
     * @param page  the page, starting at 1.
     * @param pages the number of pages; less than 1 counts as 1.
     * @param urls  gives the URL of a page.
     * @return the paging.
     */
    public static HistoryPaging of(final int page, final int pages, final IntFunction<String> urls) {
        boolean starts = page <= 1;
        boolean ends = page >= pages;
        return new HistoryPaging(page, Math.max(pages, 1), starts ? null : urls.apply(1),
                starts ? null : urls.apply(page - 1), ends ? null : urls.apply(page + 1), ends ? null : urls.apply(pages));
    }

    /**
     * @param selector the selector of the page size; its state holds the other parameters of the history, such as the
     *                 filter. {@code null} for a fixed page size.
     * @return this paging with the selector.
     */
    public HistoryPaging withSizes(final PageSizeSelector selector) {
        return new HistoryPaging(page, pages, first, newer, older, last, selector);
    }
}
