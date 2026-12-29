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
 * @param date         the date as value of a date field ({@code yyyy-MM-dd}).
 * @param location     the location.
 * @param maxOperatives  the number of operatives the briefing seeks, as submitted.
 * @param reservedPlaces the places kept for operatives the commander adds, as submitted.
 * @param historyEntry the text of the history entry.
 * @param version      the version the form was opened with.
 * @param hour         the hour of the date, {@code 00} to {@code 23} (ADR-044).
 * @param minute       the minute of the date, a multiple of five from {@code 00} to {@code 55}.
 * @param timeZone     the IANA id of the time zone of date, hour, and minute.
 * @param ced          the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record BriefingFormInput(
        String mission,
        String faction,
        String date,
        String location,
        String maxOperatives,
        String reservedPlaces,
        String historyEntry,
        Integer version,
        String hour,
        String minute,
        String timeZone,
        String ced
) {
    // Explicit constructor: it keeps the form without hour, minute, and zone (tests, older callers).
    public BriefingFormInput(final String mission, final String faction, final String date, final String location,
                             final String maxOperatives, final String reservedPlaces, final String historyEntry,
                             final Integer version) {
        this(mission, faction, date, location, maxOperatives, reservedPlaces, historyEntry, version, null, null,
                null, null);
    }
}
