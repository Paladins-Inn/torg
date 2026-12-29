/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.List;

/**
 * One page of the released articles of a kind (ADR-065), the latest release first.
 *
 * @param articles the articles of the page.
 * @param page     the shown page, starting at 1.
 * @param pages    the number of pages, at least 1.
 * @param total    the number of articles of all pages.
 */
public record CategoryView(List<ArticleTeaser> articles, int page, int pages, long total) {
    /**
     * Copies the articles.
     */
    public CategoryView {
        articles = List.copyOf(articles);
    }

    /**
     * @param all       all articles in their order.
     * @param requested the wanted page; a page that does not exist becomes the nearest one.
     * @param size      the largest number of articles of a page, at least 1.
     * @return the page.
     */
    public static CategoryView of(final List<ArticleTeaser> all, final int requested, final int size) {
        int pages = Math.max(1, Math.ceilDiv(all.size(), size));
        int page = Math.clamp(requested, 1, pages);
        return new CategoryView(all.stream().skip((page - 1L) * size).limit(size).toList(), page, pages, all.size());
    }
}
