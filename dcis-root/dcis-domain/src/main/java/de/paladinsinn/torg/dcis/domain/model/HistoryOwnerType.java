/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Locale;

/**
 * The kinds of DCIS data objects that own a history (ADR-053). The column {@code owner_type} of the table
 * {@code history_entry} stores the name of the constant. Operatives, factions, missions, briefings, and debriefs have
 * code today; the other objects add their code later and use their constant then.
 */
public enum HistoryOwnerType {
    /** Operatives. */
    OPERATIVE,
    /** Factions. */
    FACTION,
    /** User profiles. */
    USER_PROFILE,
    /** Handlers. */
    HANDLER,
    /** Commanders. */
    COMMANDER,
    /** Judges. */
    JUDGE,
    /** Orgas. */
    ORGA,
    /** Decision points of the campaign (ADR-062); the campaign itself is no data object. */
    DECISION_POINT,
    /** Missions. */
    MISSION,
    /** Notes to operatives. */
    NOTE_TO_OPERATIVE,
    /** Reports. */
    REPORT,
    /** Briefings. */
    BRIEFING,
    /** Debriefs. */
    DEBRIEF,
    /** Arbitrations. */
    ARBITRATION,
    /** The campaign (ADR-062). */
    CAMPAIGN;

    /**
     * @return the slug of the kind, for example {@code note-to-operative}; the key of its display name.
     */
    public String getSlug() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
