/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

/**
 * A briefing as tile ({@code fragments/briefingTile.jte}): the list of the briefings, the Briefings tab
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
 * @param image        the image of the mission; {@code null} without one.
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
        String ced,
        FramedImage image
) {
    /** A briefing tile without image. */
    @SuppressWarnings("java:S107") // the data of one tile
    public BriefingTileView(final String url, final String name, final String date, final String location,
                            final String commander, final String commanderUrl, final String factionLabel,
                            final boolean deleted, final Integer openPlaces, final String ced) {
        this(url, name, date, location, commander, commanderUrl, factionLabel, deleted, openPlaces, ced, null);
    }

    /**
     * @param shown the image; may be {@code null}.
     * @return the tile with the image.
     */
    public BriefingTileView withImage(final FramedImage shown) {
        return new BriefingTileView(url, name, date, location, commander, commanderUrl, factionLabel, deleted,
                openPlaces, ced, shown);
    }

    /**
     * @param activity a briefing as activity of an operative or a commander.
     * @return the briefing tile of the activity; the commander is not part of an activity.
     */
    public static BriefingTileView of(final ActivityView activity) {
        return new BriefingTileView(activity.url(), activity.name(), activity.date(), activity.location(), null, null,
                activity.factionLabel(), activity.deleted(), null, activity.ced(), activity.image());
    }
}
