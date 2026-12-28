/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.util.List;
import java.util.Set;

/**
 * The main page of a faction (ADR-065), from top to bottom: the news ticker, a random choice of the notes to operatives,
 * the lead article, the latest decision points, and the latest missions and reports. No article appears twice.
 *
 * @param faction        the faction of the page.
 * @param ticker         the ticker items, the latest happening first.
 * @param notes          the randomly chosen notes to operatives.
 * @param lead           the most recently released article of any kind, or {@code null} if none is released.
 * @param decisionPoints the latest decision points, the latest happening first.
 * @param activities     the latest missions and reports together, the latest release first.
 * @param more           the kinds among notes to operatives, decision points, missions, and reports with at least one
 *                       article that is not on the page.
 * @param briefings      whether released briefings exist; the page does not show them, apart from the lead article.
 */
public record MainPageView(String faction, List<TickerItem> ticker, List<ArticleTeaser> notes, ArticleTeaser lead,
                           List<ArticleTeaser> decisionPoints, List<ArticleTeaser> activities, Set<SourceKind> more,
                           boolean briefings) {
    /**
     * Copies the collections.
     */
    public MainPageView {
        ticker = List.copyOf(ticker);
        notes = List.copyOf(notes);
        decisionPoints = List.copyOf(decisionPoints);
        activities = List.copyOf(activities);
        more = Set.copyOf(more);
    }
}
