/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.List;

/**
 * The model of the main page template {@code cen/pages/home.jte} (ADR-065). Every teaser text is already sanitised HTML.
 *
 * @param frame          the page frame.
 * @param heading        the page heading, the one {@code h1}.
 * @param ticker         the entries of the news ticker.
 * @param tickerSeconds  the duration of one pass of the ticker in seconds; it grows with the number of entries.
 * @param notes          the notes to operatives.
 * @param lead           the lead article, or {@code null} if no article is released.
 * @param decisionPoints the latest decision points.
 * @param activities     the latest missions and reports together.
 * @param briefings      the category page of the briefings, or {@code null} without a released briefing.
 */
public record HomePage(CenFrame frame, String heading, List<TickerEntry> ticker, int tickerSeconds, SectionView notes,
                       TeaserView lead, SectionView decisionPoints, SectionView activities, String briefings) {
    /**
     * Copies the ticker.
     */
    public HomePage {
        ticker = List.copyOf(ticker);
    }
}
