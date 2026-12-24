/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * DCIS rule for the data of a briefing.
 *
 * <p>Mission, faction, and date are mandatory. The time zone of the date is a known IANA zone id
 * ({@link TimeZoneIds}); a briefing without zone uses UTC. The location has 1 to {@value #LOCATION_MAX_LENGTH} characters. A
 * briefing seeks {@value #MAX_OPERATIVES_MIN} to {@value #MAX_OPERATIVES_MAX} operatives and reserves 0 to that number
 * of places. The
 * commander is optional: a briefing without commander belongs to the organisation; the use case makes the caller the
 * commander of a new briefing. Whether the mission exists and whether the faction is one of the factions of the
 * mission is checked by the use case. Validated in the use case per constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class BriefingPolicy {
    /** Maximum length of the location. */
    public static final int LOCATION_MAX_LENGTH = 200;
    /** The least number of operatives a briefing seeks. */
    public static final int MAX_OPERATIVES_MIN = 1;
    /** The greatest number of operatives a briefing seeks. */
    public static final int MAX_OPERATIVES_MAX = 99;

    /**
     * @param briefing the briefing to check.
     * @return the violations found as translatable codes; empty if the briefing is valid.
     */
    public List<Violation> violationsOf(final Briefing briefing) {
        List<Violation> result = new ArrayList<>();
        if (briefing.getMission() == null) {
            result.add(Violation.of("mission", Violation.REQUIRED));
        }
        if (briefing.getFaction() == null || briefing.getFaction().isBlank()) {
            result.add(Violation.of("faction", Violation.REQUIRED));
        }
        if (briefing.getDate() == null) {
            result.add(Violation.of("date", Violation.REQUIRED));
        }
        if (!TimeZoneIds.isKnown(briefing.getTimeZone())) {
            result.add(Violation.of("timeZone", Violation.TIME_ZONE));
        }
        String location = briefing.getLocation();
        if (location == null || location.isBlank()) {
            result.add(Violation.of("location", Violation.REQUIRED));
        } else if (location.length() > LOCATION_MAX_LENGTH) {
            result.add(Violation.of("location", Violation.LENGTH, 1, LOCATION_MAX_LENGTH));
        }
        int maxOperatives = briefing.getMaxOperatives();
        if (maxOperatives < MAX_OPERATIVES_MIN || maxOperatives > MAX_OPERATIVES_MAX) {
            result.add(Violation.of("maxOperatives", Violation.RANGE, MAX_OPERATIVES_MIN, MAX_OPERATIVES_MAX));
        } else if (briefing.getReservedPlaces() < 0 || briefing.getReservedPlaces() > maxOperatives) {
            result.add(Violation.of("reservedPlaces", Violation.RANGE, 0, maxOperatives));
        }
        return List.copyOf(result);
    }
}
