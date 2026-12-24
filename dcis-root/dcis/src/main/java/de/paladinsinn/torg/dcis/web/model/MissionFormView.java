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
 * @param start              the start as value of a date field ({@code yyyy-MM-dd}).
 * @param period             the fields of the period picker.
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
        PeriodPicker period,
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
    /**
     * The period picker of the mission form: months, weeks, and days, and the end of the mission (ADR-044).
     *
     * @param months the months as field value.
     * @param weeks  the weeks as field value.
     * @param days   the days as field value.
     * @param endsOn the text of the end of the mission for the start and period of the form, for example "The mission
     *               ends on 8 Jan 2027 at 00:00."; the text of an unknown end if start or period is missing.
     */
    public record PeriodPicker(String months, String weeks, String days, String endsOn) {
    }
}
