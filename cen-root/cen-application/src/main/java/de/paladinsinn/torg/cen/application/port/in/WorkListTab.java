/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleState;

import java.util.Locale;
import java.util.Set;

/**
 * The tabs of the work list of the editors (ADR-065): each state of an article belongs to one of them.
 */
public enum WorkListTab {
    /** The articles that no reader sees; the default. */
    UNPUBLISHED(Set.of(ArticleState.DRAFT, ArticleState.IN_EDIT, ArticleState.WITHDRAWN)),
    /** The articles that the readers see. */
    PUBLISHED(Set.of(ArticleState.RELEASED));

    private final Set<ArticleState> states;

    WorkListTab(final Set<ArticleState> states) {
        this.states = states;
    }

    /**
     * @param value the value of a query parameter; may be {@code null}.
     * @return the tab; {@link #UNPUBLISHED} for an unknown or missing value.
     */
    public static WorkListTab of(final String value) {
        return PUBLISHED.value().equals(value) ? PUBLISHED : UNPUBLISHED;
    }

    /**
     * @return the value of the query parameter and the end of the message key, for example {@code published}.
     */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the states of the articles of the tab.
     */
    public Set<ArticleState> states() {
        return states;
    }
}
