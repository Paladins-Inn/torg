/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

/**
 * A participant of a briefing or a report as tile with portrait.
 *
 * @param url          the page of the operative.
 * @param name         the name of the operative.
 * @param portrait     the resolved portrait URL; {@code null} for the placeholder.
 * @param clearance    the symbol and name of the clearance level.
 * @param cosm         the cosm badge.
 * @param occupation   the occupation; may be {@code null}.
 * @param statusLabel  the localised participation status (tentative, confirmed, declined).
 * @param statusCss    the badge classes of the status.
 * @param crossFaction whether the operative belongs to another faction than the activity.
 * @param factionLabel the localised name of the faction of the operative.
 * @param retired      whether the operative is retired.
 */
public record ParticipantView(
        String url,
        String name,
        FramedImage portrait,
        String clearance,
        CosmBadge cosm,
        String occupation,
        String statusLabel,
        String statusCss,
        boolean crossFaction,
        String factionLabel,
        boolean retired
) {
    /** @return the address of the image as the browser loads it; {@code null} without an image. */
    public String portraitSrc() {
        return portrait == null ? null : portrait.src();
    }
}
