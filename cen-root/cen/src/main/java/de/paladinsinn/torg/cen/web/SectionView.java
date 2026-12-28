/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.List;

/**
 * An area of the main page with its tiles (ADR-065), for example the rumours. An area without tiles is not shown.
 *
 * @param area    the part of the id of the heading, for example {@code decision-point}.
 * @param title   the heading in the language of the page.
 * @param teasers the teasers in their order.
 * @param more    the links to the category pages with articles that are not on the main page.
 */
public record SectionView(String area, String title, List<TeaserView> teasers, List<More> more) {
    /**
     * Copies the lists.
     */
    public SectionView {
        teasers = List.copyOf(teasers);
        more = List.copyOf(more);
    }

    /**
     * A link to further articles of a kind.
     *
     * @param label the text, which names the kind, for example {@code More rumours}.
     * @param href  the category page.
     */
    public record More(String label, String href) {
    }
}
