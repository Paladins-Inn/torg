/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The timeline of the decision points (ADR-062): the entries in chronological order with their places, the ticks of
 * the axis, and the size of the track.
 *
 * @param frame       the layout data.
 * @param listUrl     the URL of the list of the decision points.
 * @param entries     the entries, the earliest first; empty if the reader sees no decision point.
 * @param ticks       the ticks of the axis.
 * @param levelsAbove the number of levels above the axis.
 * @param levelsBelow the number of levels below the axis.
 * @param axisWidth   the smallest width of the axis as CSS length, for example {@code 40rem}.
 */
public record DecisionPointTimelineView(Frame frame, String listUrl, List<TimelineEntryView> entries,
                                        List<TimelineTickView> ticks, int levelsAbove, int levelsBelow,
                                        String axisWidth) {
    /**
     * Copies the lists.
     *
     * @param frame       the layout data.
     * @param listUrl     the URL of the list.
     * @param entries     the entries.
     * @param ticks       the ticks.
     * @param levelsAbove the levels above the axis.
     * @param levelsBelow the levels below the axis.
     * @param axisWidth   the smallest width of the axis.
     */
    public DecisionPointTimelineView {
        entries = List.copyOf(entries);
        ticks = List.copyOf(ticks);
    }

    /**
     * @return the inline style of the track: the levels and the smallest width of the axis.
     */
    public String trackStyle() {
        return "--dcis-tl-above: " + levelsAbove + "; --dcis-tl-below: " + levelsBelow + "; --dcis-tl-axis-w: "
                + axisWidth + ";";
    }
}
