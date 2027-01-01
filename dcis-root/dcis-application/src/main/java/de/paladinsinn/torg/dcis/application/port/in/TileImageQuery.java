/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Driving port: the images of the tiles of briefings and reports. The image follows the visibility of the briefing or
 * report, not that of its mission or note to operatives: callers pass only ids of entries that the reader already sees.
 * Ids without an image are absent from the result.
 */
public interface TileImageQuery {
    /**
     * @param briefings the briefings that the reader sees.
     * @return the image of the mission by briefing id.
     */
    Map<UUID, String> briefingImages(Collection<UUID> briefings);

    /**
     * @param reports the reports that the reader sees.
     * @return by report id the image of the report, or else that of the note to operatives that it answers.
     */
    Map<UUID, String> reportImages(Collection<UUID> reports);
}
