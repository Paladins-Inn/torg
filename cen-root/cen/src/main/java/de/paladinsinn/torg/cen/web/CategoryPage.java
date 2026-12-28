/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.content.paging.PagerLinks;

import java.util.List;

/**
 * The model of the category page template {@code cen/pages/category.jte} (ADR-065): the released articles of one kind as
 * tiles, as a list, or as a calendar. The title of the frame is the name of the category.
 *
 * @param frame    the page frame.
 * @param layout   the shown view.
 * @param views    the switch between the views.
 * @param teasers  the articles of the page; empty in the calendar.
 * @param paging   the pager, or {@code null} in the calendar.
 * @param calendar the calendar, or {@code null} in the other views.
 */
public record CategoryPage(CenFrame frame, CategoryLayout layout, List<ViewLink> views, List<TeaserView> teasers,
                           PagerLinks paging, CalendarView calendar) {
    /**
     * Copies the lists.
     */
    public CategoryPage {
        views = List.copyOf(views);
        teasers = List.copyOf(teasers);
    }

    /**
     * An entry of the switch between the views.
     *
     * @param label   the name of the view in the language of the page.
     * @param icon    the class of the icon.
     * @param href    the category page in this view.
     * @param current whether the page shows this view.
     */
    public record ViewLink(String label, String icon, String href, boolean current) {
    }
}
