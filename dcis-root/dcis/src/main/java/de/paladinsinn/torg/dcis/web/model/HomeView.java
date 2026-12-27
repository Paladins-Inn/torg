/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The home page of the DCIS ({@code pages/home.jte}): the article {@code home}, if there is one, and the bulletin board
 * of the faction of the session, that is the active notes to operatives and the briefings with open places. The page
 * is public; the details of the entries need a login.
 *
 * @param frame        the layout data.
 * @param articleTitle the title of the article {@code home}; {@code null} if there is no such article.
 * @param articleHtml  the sanitised HTML of the article; {@code null} if there is no such article.
 * @param notes        the active notes to operatives of the faction.
 * @param briefings    the briefings with open places as list; {@code null} if they are shown as calendar.
 * @param calendar     the briefings with open places as calendar of one month; {@code null} if they are shown as
 *                     list.
 * @param decisionPoints the rated decision points of the faction as tiles (ADR-062), below the article.
 * @param articleLanguage the language tag of the shown variant of the article, the {@code lang} of its title and text;
 *                       {@code null} if there is no such article.
 */
public record HomeView(
        Frame frame,
        String articleTitle,
        String articleHtml,
        List<NoteTile> notes,
        HomeBriefingsView briefings,
        CalendarSectionView calendar,
        List<DecisionPointTileView> decisionPoints,
        String articleLanguage
) {
    /**
     * Without decision points.
     *
     * @param frame        the layout data.
     * @param articleTitle the title of the article {@code home}.
     * @param articleHtml  the sanitised HTML of the article.
     * @param notes        the active notes to operatives of the faction.
     * @param briefings    the briefings with open places as list.
     * @param calendar     the briefings with open places as calendar.
     */
    // Explicit constructor: it keeps the signature from before the decision points (ADR-062).
    public HomeView(final Frame frame, final String articleTitle, final String articleHtml, final List<NoteTile> notes,
                    final HomeBriefingsView briefings, final CalendarSectionView calendar) {
        this(frame, articleTitle, articleHtml, notes, briefings, calendar, List.of(), null);
    }
}
