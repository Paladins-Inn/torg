/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleState;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * One page of the work list of the editors (ADR-065). The list is sorted by the state in the order of
 * {@link ArticleState} and within a state by the last change, so the articles of a state follow each other, also across
 * the pages.
 *
 * @param articles the articles of the page.
 * @param page     the shown page, starting at 1.
 * @param counts   the number of found articles of all pages by state; a state without articles may be missing.
 */
public record WorkList(List<EditorArticleSummary> articles, int page, Map<ArticleState, Long> counts) {
    /** The number of articles of a page. */
    public static final int PAGE_SIZE = 25;
    /** The list of an editor who may not edit the faction. */
    public static final WorkList EMPTY = new WorkList(List.of(), 1, Map.of());

    /**
     * Copies the collections.
     */
    public WorkList {
        articles = List.copyOf(articles);
        counts = Map.copyOf(counts);
    }

    /**
     * @param counts the number of found articles by state.
     * @return the number of pages, at least 1.
     */
    public static int pages(final Map<ArticleState, Long> counts) {
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return (int) Math.max(1, Math.ceilDiv(total, PAGE_SIZE));
    }

    /**
     * @return the number of pages, at least 1.
     */
    public int pages() {
        return pages(counts);
    }

    /**
     * @return the number of found articles of all pages.
     */
    public long total() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * @param state a state.
     * @return the number of found articles of all pages in the state.
     */
    public long count(final ArticleState state) {
        return counts.getOrDefault(state, 0L);
    }

    /**
     * @param state a state with articles.
     * @return the page with the first article of the state, starting at 1.
     */
    public int pageOf(final ArticleState state) {
        long before = Arrays.stream(ArticleState.values()).filter(other -> other.compareTo(state) < 0)
                .mapToLong(this::count).sum();
        return (int) (before / PAGE_SIZE) + 1;
    }
}
