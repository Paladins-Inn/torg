/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.Frame;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Where the faction switch of the sidebar leads (ADR-043). The page of a single object of a faction (an operative, a
 * mission, a briefing, a debrief, a report, or a note to operatives) and every page below it belong to the old faction,
 * so the switch leads to the list of that type instead. Every other page stays: the lists, the calendar, the forms that
 * create an object in the selected faction, the user profiles (which are global), the articles, and the faction pages.
 */
final class FactionSwitchTargets {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private FactionSwitchTargets() {
    }

    /** The lists of the types whose objects belong to factions. */
    private static final List<String> LISTS = List.of(Frame.OPERATIVES, Frame.MISSIONS, Frame.BRIEFINGS,
            Frame.DEBRIEFS, Frame.REPORTS, Frame.NOTES_TO_OPERATIVES);
    /** A list path followed by the id of one object and, optionally, a page below it. */
    private static final Pattern OBJECT_PAGE = Pattern.compile(
            "^(" + String.join("|", LISTS.stream().map(Pattern::quote).toList()) + ")/" + PageSupport.UUID_PATTERN
                    + "(?:/.*)?$");

    /**
     * @param path the local path the user came from, below the context path; it may carry a query.
     * @return the list of the type if the path names one object of a faction; the path itself otherwise.
     */
    static String targetOf(final String path) {
        int query = path.indexOf('?');
        var matcher = OBJECT_PAGE.matcher(query < 0 ? path : path.substring(0, query));
        return matcher.matches() ? matcher.group(1) : path;
    }
}
