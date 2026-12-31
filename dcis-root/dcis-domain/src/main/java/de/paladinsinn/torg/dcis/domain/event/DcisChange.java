/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

/**
 * The kind of change that a {@link HistoryEvent} reports. The adapter of the module {@code dcis} maps the events of the
 * published areas to the routing keys of the event catalogue: {@code created}, {@code updated}, {@code deleted}, and
 * the events of the domain. A change that matches an event of the domain is sent as that event instead of
 * {@code updated}.
 *
 * @author klenkes74
 * @since 4.1.0
 */
public enum DcisChange {
    /** The object was created (for a briefing: scheduled; for a debrief or a report: submitted). */
    CREATED,
    /** The object was changed or restored. */
    UPDATED,
    /** The object was deleted (softly) or pseudonymized. */
    DELETED,
    /** A mission became published. */
    PUBLISHED,
    /** A decision point was rated, and its awards were booked. */
    RATED,
    /** The rating of a decision point booked XP on the XP account of a faction. */
    BOOKED,
    /** The date, the time zone, or the location of a briefing changed. */
    RESCHEDULED,
    /** An operative was registered, approved, confirmed, declined, added, removed, or debriefed. */
    REGISTRATION_CHANGED,
    /** A judge was assigned to an arbitration, or the preceding judge was removed. */
    JUDGE_ASSIGNED,
    /** No judge is free for an arbitration. */
    WITHOUT_JUDGE,
    /** The first judgment of an arbitration was recorded. */
    CONCLUDED,
    /** The object did not change; the use case only writes history entries, for example a blacklisting party. */
    NOTED
}
