/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

/**
 * The kinds of DCIS objects that Core Earth News receives (ADR-065). Each kind is one area of the DCIS events.
 */
public enum SourceKind {
    /** A note to operatives; area {@code note-to-operatives}. */
    NOTE_TO_OPERATIVES("note-to-operatives"),
    /** A mission; area {@code mission}. */
    MISSION("mission"),
    /** A decision point of the campaign; area {@code decision-point}. */
    DECISION_POINT("decision-point"),
    /** A report; area {@code report}. */
    REPORT("report"),
    /** A briefing; area {@code briefing}. */
    BRIEFING("briefing"),
    /** An operative; area {@code operative}. */
    OPERATIVE("operative");

    private final String area;

    SourceKind(final String area) {
        this.area = area;
    }

    /**
     * @return the area of the DCIS events, for example {@code mission}.
     */
    public String area() {
        return area;
    }

    /**
     * @return {@code true} for the kinds of the news ticker: notes to operatives, missions, and decision points.
     */
    public boolean isTickerKind() {
        return this == NOTE_TO_OPERATIVES || this == MISSION || this == DECISION_POINT;
    }

    /**
     * @return {@code true} for decision points: they belong to the campaign, get a draft for every faction, and never
     *         expire.
     */
    public boolean isCampaignWide() {
        return this == DECISION_POINT;
    }
}
