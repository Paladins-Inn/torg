/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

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
 * @param imageSrc     the title image of a report as the browser loads it; {@code null} if there is none.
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
        String imageSrc
) {
}
