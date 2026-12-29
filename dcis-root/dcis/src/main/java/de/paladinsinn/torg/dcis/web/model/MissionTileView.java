/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

/**
 * A mission as tile ({@code fragments/missionTile.jte}): the list of the missions and the tile beside the briefing form
 * and the briefing detail page.
 *
 * @param url       the detail page.
 * @param name      the name of the mission.
 * @param image     the title image as the browser loads it; {@code null} if the mission has none.
 * @param start     the localised start.
 * @param published whether the mission is published.
 * @param factions  the localised names of the factions, joined.
 * @param deleted   whether the mission is deleted.
 * @param ced       the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record MissionTileView(String url, String name, FramedImage image, String start, boolean published,
                              String factions, boolean deleted, String ced) {
    /** @return the address of the image as the browser loads it; {@code null} without an image. */
    public String imageSrc() {
        return image == null ? null : image.src();
    }
}
