/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A briefing as tile without an image.
 *
 * @param url          the page of the briefing.
 * @param name         the name of the mission.
 * @param date         the localised date.
 * @param location     the location; may be {@code null}.
 * @param commander    the commander; {@code null} if the reader may not see it.
 * @param commanderUrl the page of the commander; {@code null} if the commander is hidden.
 * @param factionLabel the localised faction of the briefing.
 * @param deleted      whether the briefing is deleted.
 */
public record BriefingTileView(
        String url,
        String name,
        String date,
        String location,
        String commander,
        String commanderUrl,
        String factionLabel,
        boolean deleted
) {
}
