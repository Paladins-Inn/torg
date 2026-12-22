/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The form to create or edit a mission.
 *
 * @param frame              the layout data.
 * @param create             whether a mission is created.
 * @param action             the target of the form.
 * @param cancelUrl          where cancel leads to.
 * @param id                 the id of the mission; {@code null} when creating.
 * @param version            the version the form was opened with; {@code null} when creating.
 * @param name               the name.
 * @param description        the description.
 * @param start              the start as value of a date-time field.
 * @param period             the period as ISO 8601 text.
 * @param published          whether the mission is published.
 * @param driveThruUrl       the DriveThruRPG URL.
 * @param successCriteria    the criteria of a success.
 * @param goodSuccessCriteria the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param canAssignFactions  whether the user may choose the factions.
 * @param factions           the factions to choose from, the assigned ones selected.
 * @param historyEntry       the text of the history entry.
 * @param historyUrl         the history fragment; {@code null} when creating.
 * @param errors             the localised errors.
 * @param imageUrl           the URL of the title image for the URL input; {@code null} for none.
 * @param imageSrc           the preview of the stored title image as the browser loads it; {@code null} for none.
 */
public record MissionFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        Integer version,
        String name,
        String description,
        String start,
        String period,
        boolean published,
        String driveThruUrl,
        String successCriteria,
        String goodSuccessCriteria,
        String outstandingSuccessCriteria,
        boolean canAssignFactions,
        List<Option> factions,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        String imageUrl,
        String imageSrc
) {
}
