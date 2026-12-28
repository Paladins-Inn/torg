/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.List;

/**
 * A section of the main page with its grid of tiles (ADR-065), for example the missions.
 *
 * @param area    the area of the kind, for example {@code mission}; part of the id of the heading.
 * @param title   the heading in the language of the page.
 * @param teasers the teasers, the latest release first.
 */
public record SectionView(String area, String title, List<TeaserView> teasers) {
    /**
     * Copies the teasers.
     */
    public SectionView {
        teasers = List.copyOf(teasers);
    }
}
