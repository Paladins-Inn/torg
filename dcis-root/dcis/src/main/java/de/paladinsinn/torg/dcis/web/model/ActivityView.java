/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

/**
 * A briefing or a report as tile: {@code fragments/reportTile.jte} for a report, {@code fragments/briefingTile.jte} for
 * a briefing ({@code fragments/activityTile.jte} chooses).
 *
 * @param type         {@code briefing} or {@code report}; decides the icon.
 * @param typeLabel    the localised type.
 * @param url          the page of the activity.
 * @param name         the name (mission or report name).
 * @param date         the localised date.
 * @param location     the location; may be {@code null}.
 * @param statusLabel  the localised participation status of the shown operative; {@code null} if none.
 * @param statusCss    the badge classes of the status; {@code null} if none.
 * @param successLabel the localised success; {@code null} if the activity has none yet.
 * @param factionLabel the localised faction of the activity.
 * @param crossFaction whether the shown operative belongs to another faction than the activity.
 * @param deleted      whether the activity is deleted.
 * @param image        the title image of a report as the browser loads it; {@code null} if there is none.
 * @param successText  the text of the personal rating of the shown operative; {@code null} if none or not visible.
 * @param arbitrationUrl the start form of an arbitration about the debrief or the report; {@code null} if the
 *                       reader may not start one.
 * @param ced            the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record ActivityView(
        String type,
        String typeLabel,
        String url,
        String name,
        String date,
        String location,
        String statusLabel,
        String statusCss,
        String successLabel,
        String factionLabel,
        boolean crossFaction,
        boolean deleted,
        FramedImage image,
        String successText,
        String arbitrationUrl,
        String ced
) {
    /**
     * A tile without the text of a personal rating and without the button of an arbitration.
     *
     * @param type         {@code briefing} or {@code report}.
     * @param typeLabel    the localised type.
     * @param url          the page of the activity.
     * @param name         the name (mission or report name).
     * @param date         the localised date.
     * @param location     the location; may be {@code null}.
     * @param statusLabel  the localised participation status; {@code null} if none.
     * @param statusCss    the badge classes of the status; {@code null} if none.
     * @param successLabel the localised success; {@code null} if none.
     * @param factionLabel the localised faction of the activity.
     * @param crossFaction whether the shown operative belongs to another faction than the activity.
     * @param deleted      whether the activity is deleted.
     * @param image        the title image of a report; {@code null} if there is none.
     */
    @SuppressWarnings("java:S107") // the data of one tile, as the canonical constructor
    public ActivityView(final String type, final String typeLabel, final String url, final String name,
                        final String date, final String location, final String statusLabel, final String statusCss,
                        final String successLabel, final String factionLabel, final boolean crossFaction,
                        final boolean deleted, final FramedImage image) {
        this(type, typeLabel, url, name, date, location, statusLabel, statusCss, successLabel, factionLabel,
                crossFaction, deleted, image, null, null, null);
    }

    /**
     * @param shown the image; may be {@code null}.
     * @return the tile with the image.
     */
    public ActivityView withImage(final FramedImage shown) {
        return new ActivityView(type, typeLabel, url, name, date, location, statusLabel, statusCss, successLabel,
                factionLabel, crossFaction, deleted, shown, successText, arbitrationUrl, ced);
    }

    /** @return the address of the image as the browser loads it; {@code null} without an image. */
    public String imageSrc() {
        return image == null ? null : image.src();
    }
}
