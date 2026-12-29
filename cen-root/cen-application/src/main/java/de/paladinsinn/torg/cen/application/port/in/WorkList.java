/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleState;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One page of the work list of the editors (ADR-065). The list is sorted by the state in the order of
 * {@link ArticleState} and within a state by the last change.
 *
 * @param articles the articles of the page.
 * @param page     the shown page, starting at 1.
 * @param pages    the number of pages, at least 1.
 * @param total    the number of found articles of all pages.
 * @param counts   the number of articles by state that pass the filter without its states, so also those of the other tab; a
 *                 state without articles may be missing.
 */
public record WorkList(List<EditorArticleSummary> articles, int page, int pages, long total,
                       Map<ArticleState, Long> counts) {
    /** The list of an editor who may not edit the faction. */
    public static final WorkList EMPTY = new WorkList(List.of(), 1, 1, 0, Map.of());

    /**
     * Copies the collections.
     */
    public WorkList {
        articles = List.copyOf(articles);
        counts = Map.copyOf(counts);
    }

    /**
     * @param states some states.
     * @return the number of articles in one of the states.
     */
    public long count(final Set<ArticleState> states) {
        return count(counts, states);
    }

    /**
     * @param counts the number of articles by state.
     * @param states some states.
     * @return the number of articles in one of the states.
     */
    public static long count(final Map<ArticleState, Long> counts, final Set<ArticleState> states) {
        return states.stream().mapToLong(state -> counts.getOrDefault(state, 0L)).sum();
    }
}
