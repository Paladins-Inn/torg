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
 * <p>Mission, faction, and date are mandatory. The location has 1 to {@value #LOCATION_MAX_LENGTH} characters. The
 * commander is optional: a briefing without commander belongs to the organisation; the use case makes the caller the
 * commander of a new briefing. Whether the mission exists and whether the faction is one of the factions of the
 * mission is checked by the use case. Validated in the use case per constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class BriefingPolicy {
    /** Maximum length of the location. */
    public static final int LOCATION_MAX_LENGTH = 200;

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
        String location = briefing.getLocation();
        if (location == null || location.isBlank()) {
            result.add(Violation.of("location", Violation.REQUIRED));
        } else if (location.length() > LOCATION_MAX_LENGTH) {
            result.add(Violation.of("location", Violation.LENGTH, 1, LOCATION_MAX_LENGTH));
        }
        return List.copyOf(result);
    }
}
