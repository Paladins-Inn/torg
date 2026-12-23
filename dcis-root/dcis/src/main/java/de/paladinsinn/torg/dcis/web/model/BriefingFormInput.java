/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The submitted fields of the briefing form.
 *
 * @param mission      the id of the mission.
 * @param faction      the faction of the briefing.
 * @param date         the date as value of a date-time field.
 * @param location     the location.
 * @param maxOperatives  the number of operatives the briefing seeks, as submitted.
 * @param reservedPlaces the places kept for operatives the commander adds, as submitted.
 * @param historyEntry the text of the history entry.
 * @param version      the version the form was opened with.
 */
public record BriefingFormInput(
        String mission,
        String faction,
        String date,
        String location,
        String maxOperatives,
        String reservedPlaces,
        String historyEntry,
        Integer version
) {
}
