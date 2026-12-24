/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.timeline;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The faction badges of an entry of the timeline (ADR-062): one badge per distinct logo. Several factions often use
 * the logo of the same cosm; that logo appears only once and names all of them. A faction without any logo gets a text
 * badge of its own.
 */
public final class TimelineBadges {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private TimelineBadges() {
    }

    /**
     * A faction as the timeline shows it.
     *
     * @param name    the display name of the faction.
     * @param logoUrl the URL of its logo (its own, else the one of its cosm); {@code null} for none.
     */
    public record Look(String name, String logoUrl) {
    }

    /**
     * A badge.
     *
     * @param logoUrl the URL of the logo; {@code null} for a text badge.
     * @param names   the display names of the factions of the badge, in the given order; one name for a text badge.
     */
    public record Badge(String logoUrl, List<String> names) {
        /**
         * Copies the names.
         *
         * @param logoUrl the URL of the logo.
         * @param names   the names of the factions.
         */
        public Badge {
            names = List.copyOf(names);
        }
    }

    /**
     * @param factions the factions of the entry, in the order of the badges.
     * @return the badges: one per distinct logo at the place of its first faction, and one text badge per faction
     * without a logo.
     */
    public static List<Badge> of(final List<Look> factions) {
        Map<Object, List<String>> groups = new LinkedHashMap<>();
        Map<Object, String> logos = new LinkedHashMap<>();
        for (int index = 0; index < factions.size(); index++) {
            Look faction = factions.get(index);
            // A faction without a logo is a group of its own: its place in the list is the key.
            Object key = faction.logoUrl() != null ? faction.logoUrl() : Integer.valueOf(index);
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(faction.name());
            logos.put(key, faction.logoUrl());
        }
        List<Badge> result = new ArrayList<>();
        groups.forEach((key, names) -> result.add(new Badge(logos.get(key), names)));
        return result;
    }
}
