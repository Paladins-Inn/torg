/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The form to create or edit a briefing.
 *
 * @param frame        the layout data.
 * @param create       whether a briefing is created.
 * @param action       the target of the form.
 * @param cancelUrl    where cancel leads to.
 * @param id           the id of the briefing; {@code null} when creating.
 * @param version      the version the form was opened with; {@code null} when creating.
 * @param missions     the missions to choose from (when creating).
 * @param missionName  the name of the mission (when editing).
 * @param factions     the factions to choose from.
 * @param date         the date as value of a date-time field.
 * @param location     the location.
 * @param maxOperatives  the number of operatives the briefing seeks.
 * @param reservedPlaces the places kept for operatives the commander adds.
 * @param historyEntry the text of the history entry.
 * @param historyUrl   the history fragment; {@code null} when creating.
 * @param errors       the localised errors.
 */
public record BriefingFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        Integer version,
        List<Option> missions,
        String missionName,
        List<Option> factions,
        String date,
        String location,
        String maxOperatives,
        String reservedPlaces,
        String historyEntry,
        String historyUrl,
        List<String> errors
) {
}
