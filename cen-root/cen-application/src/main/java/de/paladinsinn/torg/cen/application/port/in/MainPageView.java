/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.List;

/**
 * The main page of a faction (ADR-065), from top to bottom: the news ticker, the row of three teasers of the
 * second-latest decision point and its two predecessors, the lead article of the latest decision point, and the column
 * sections of the other kinds.
 *
 * @param faction        the faction of the page.
 * @param ticker         the ticker items, the latest happening first.
 * @param decisionPoints the up to three teasers above the lead article: the second-latest decision point first.
 * @param lead           the latest decision point, or {@code null} if none is released.
 * @param sections       the non-empty sections in the order missions, notes to operatives, reports, briefings, and
 *                       operatives.
 */
public record MainPageView(String faction, List<TickerItem> ticker, List<ArticleTeaser> decisionPoints,
                           ArticleTeaser lead, List<NewsSection> sections) {
    /**
     * Copies the lists.
     */
    public MainPageView {
        ticker = List.copyOf(ticker);
        decisionPoints = List.copyOf(decisionPoints);
        sections = List.copyOf(sections);
    }
}
