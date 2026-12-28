/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.List;

/**
 * The model of the main page template {@code cen/pages/home.jte} (ADR-065): the frame, the news ticker, the row of the
 * earlier decision points, the lead article, and the sections. Every teaser text is already sanitised HTML.
 *
 * @param frame          the page frame.
 * @param heading        the page heading, the one {@code h1}.
 * @param ticker         the entries of the news ticker.
 * @param tickerSeconds  the duration of one pass of the ticker in seconds; it grows with the number of entries.
 * @param decisionPoints the second-latest decision point and its two predecessors.
 * @param lead           the latest decision point, or {@code null} if none is released.
 * @param sections       the sections with their tiles.
 */
public record HomePage(CenFrame frame, String heading, List<TickerEntry> ticker, int tickerSeconds,
                       List<TeaserView> decisionPoints, TeaserView lead, List<SectionView> sections) {
    /**
     * Copies the lists.
     */
    public HomePage {
        ticker = List.copyOf(ticker);
        decisionPoints = List.copyOf(decisionPoints);
        sections = List.copyOf(sections);
    }
}
