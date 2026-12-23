/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Search criteria for briefings, for lists and for the briefing calendar (the faction is always given separately).
 *
 * @param mission        only briefings of this mission; {@code null} for any.
 * @param commander      only briefings of this commander (id of the user profile); {@code null} for any. Only the managers
 *                       and the commander themself may name a commander.
 * @param from           only briefings at or after this time; {@code null} for no lower bound.
 * @param to             only briefings before this time; {@code null} for no upper bound.
 * @param includeDeleted {@code true} to include deleted briefings; only {@code ADMIN}, {@code JUDGE}, and {@code ORGA}
 *                       may ask for them (ADR-007, {@link DeletedEntries}).
 * @param openPlacesOnly {@code true} to return only briefings with open places ({@code Briefing#openPlaces()}): fewer
 *                       confirmed registrations than the operatives sought minus the reserved places.
 * @author klenkes74
 * @since 2.0.1
 */
public record BriefingFilter(UUID mission, UUID commander, OffsetDateTime from, OffsetDateTime to,
                             boolean includeDeleted, boolean openPlacesOnly) {
    /**
     * A filter that does not ask for open places.
     *
     * @param mission        only briefings of this mission; {@code null} for any.
     * @param commander      only briefings of this commander; {@code null} for any.
     * @param from           only briefings at or after this time; {@code null} for no lower bound.
     * @param to             only briefings before this time; {@code null} for no upper bound.
     * @param includeDeleted {@code true} to include deleted briefings.
     */
    public BriefingFilter(final UUID mission, final UUID commander, final OffsetDateTime from, final OffsetDateTime to,
                          final boolean includeDeleted) {
        this(mission, commander, from, to, includeDeleted, false);
    }

    /** @return a filter matching all active briefings. */
    public static BriefingFilter all() {
        return new BriefingFilter(null, null, null, null, false);
    }

    /**
     * @param mission the id of the mission.
     * @return a filter matching the active briefings of the mission.
     */
    public static BriefingFilter ofMission(final UUID mission) {
        return new BriefingFilter(mission, null, null, null, false);
    }

    /**
     * @param commander the id of the user profile of the commander.
     * @return a filter matching the active briefings of the commander, for the page of the commander.
     */
    public static BriefingFilter ofCommander(final UUID commander) {
        return new BriefingFilter(null, commander, null, null, false);
    }

    /**
     * @param from the start of the range (inclusive).
     * @param to   the end of the range (exclusive).
     * @return a filter matching the active briefings in the range, for the briefing calendar.
     */
    public static BriefingFilter between(final OffsetDateTime from, final OffsetDateTime to) {
        return new BriefingFilter(null, null, from, to, false);
    }

    /**
     * @param from the earliest date (inclusive); {@code null} for no lower bound.
     * @return a filter matching the active briefings with open places at or after the date, for the bulletin board.
     */
    public static BriefingFilter withOpenPlacesFrom(final OffsetDateTime from) {
        return new BriefingFilter(null, null, from, null, false, true);
    }
}
