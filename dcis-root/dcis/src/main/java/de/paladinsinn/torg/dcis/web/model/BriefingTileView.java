/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A briefing as tile without an image ({@code fragments/briefingTile.jte}): the list of the briefings, the Briefings tab
 * of a mission, the Missions tab of a commander, and the Briefings tab of an operative.
 *
 * @param url          the page of the briefing.
 * @param name         the name of the mission.
 * @param date         the localised date.
 * @param location     the location; may be {@code null}.
 * @param commander    the commander; {@code null} if the reader may not see it.
 * @param commanderUrl the page of the commander; {@code null} if the commander is hidden.
 * @param factionLabel the localised faction of the briefing.
 * @param deleted      whether the briefing is deleted.
 * @param openPlaces   the open places of the briefing; {@code null} if the tile does not know them, like the tile of
 *                     an activity of an operative.
 * @param ced          the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record BriefingTileView(
        String url,
        String name,
        String date,
        String location,
        String commander,
        String commanderUrl,
        String factionLabel,
        boolean deleted,
        Integer openPlaces,
        String ced
) {
    /**
     * @param activity a briefing as activity of an operative or a commander.
     * @return the briefing tile of the activity; the commander is not part of an activity.
     */
    public static BriefingTileView of(final ActivityView activity) {
        return new BriefingTileView(activity.url(), activity.name(), activity.date(), activity.location(), null, null,
                activity.factionLabel(), activity.deleted(), null, activity.ced());
    }
}
