/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * An entry of the timeline of the decision points (ADR-062).
 *
 * @param id         the id of the decision point, for the HTML ids.
 * @param url        the URL of the detail page.
 * @param name       the name.
 * @param date       the localised date of the target time in the zone of the user.
 * @param isoDate    the same date as ISO 8601 date, for the {@code datetime} attribute.
 * @param label      the accessible name of the link: name and date.
 * @param factions   the localised text that names the factions, the faction of the colour first.
 * @param position   the position of the stem on the axis as CSS percentage.
 * @param above      {@code true} above the axis, {@code false} below it.
 * @param level      the level on its side, starting at {@code 0}.
 * @param cssClass   the CSS classes of the colour: the cosm of the leading faction, or empty for the brand colour.
 * @param badges     the logo and text badges of the factions.
 * @param stateLabel the localised state of an open or due decision point; {@code null} for a rated one.
 * @param ced        the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record TimelineEntryView(String id, String url, String name, String date, String isoDate, String label,
                                String factions, String position, boolean above, int level, String cssClass,
                                List<TimelineBadgeView> badges, String stateLabel, String ced) {
    /**
     * Copies the badges.
     *
     * @param id         the id of the decision point.
     * @param url        the URL of the detail page.
     * @param name       the name.
     * @param date       the localised date.
     * @param isoDate    the ISO date.
     * @param label      the accessible name.
     * @param factions   the text of the factions.
     * @param position   the position on the axis.
     * @param above      the side.
     * @param level      the level.
     * @param cssClass   the CSS classes of the colour.
     * @param badges     the badges.
     * @param stateLabel the state of an unrated decision point.
     */
    public TimelineEntryView {
        badges = List.copyOf(badges);
    }
}
