/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The submitted fields of the mission form.
 *
 * @param name               the name.
 * @param description        the description.
 * @param start              the start as value of a date-time field.
 * @param period             the period as ISO 8601 text.
 * @param published          whether the mission is published; {@code null} if the checkbox is missing.
 * @param driveThruUrl       the DriveThruRPG URL.
 * @param successCriteria    the criteria of a success.
 * @param goodSuccessCriteria the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param factions           the chosen factions; only used for ORGA and ADMIN.
 * @param historyEntry       the text of the history entry.
 * @param version            the version the form was opened with.
 */
public record MissionFormInput(
        String name,
        String description,
        String start,
        String period,
        Boolean published,
        String driveThruUrl,
        String successCriteria,
        String goodSuccessCriteria,
        String outstandingSuccessCriteria,
        List<String> factions,
        String historyEntry,
        Integer version
) {
}
