/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * The submitted fields of the mission form.
 *
 * @param name               the name.
 * @param description        the description.
 * @param start              the start as value of a date field ({@code yyyy-MM-dd}): 00:00 of the day in the zone
 *                           of the user (ADR-044).
 * @param period             the period as ISO 8601 text; read only if the period picker sent none of its fields
 *                           (older callers).
 * @param published          whether the mission is published; {@code null} if the checkbox is missing.
 * @param driveThruUrl       the DriveThruRPG URL.
 * @param successCriteria    the criteria of a success.
 * @param goodSuccessCriteria the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param factions           the chosen factions; only used for ORGA and ADMIN.
 * @param historyEntry       the text of the history entry.
 * @param shownPublished     whether the form showed the mission as published; {@code null} for a new mission.
 * @param shownFactions      the slugs of the factions that the form showed as assigned; a faction that somebody else
 *         removed meanwhile does not come back.
 * @param imageUrl           the external URL or the stored URL of the title image; blank for none.
 * @param imageFile          the uploaded title image, if any; it replaces the URL.
 * @param imageRemove        whether the user removes the title image; {@code null} if the check box is missing.
 * @param periodMonths       the months of the period picker; blank counts as zero.
 * @param periodWeeks        the weeks of the period picker, seven days each; blank counts as zero.
 * @param periodDays         the days of the period picker; blank counts as zero.
 * @param ced                the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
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
        Boolean shownPublished,
        List<String> shownFactions,
        String imageUrl,
        MultipartFile imageFile,
        Boolean imageRemove,
        String periodMonths,
        String periodWeeks,
        String periodDays,
        String ced
) {
    // Explicit constructor: it keeps the form without image fields (tests, older callers) and leaves them empty.
    public MissionFormInput(final String name, final String description, final String start, final String period,
                            final Boolean published, final String driveThruUrl, final String successCriteria,
                            final String goodSuccessCriteria, final String outstandingSuccessCriteria,
                            final List<String> factions, final String historyEntry) {
        this(name, description, start, period, published, driveThruUrl, successCriteria, goodSuccessCriteria,
                outstandingSuccessCriteria, factions, historyEntry, null, null, null);
    }

    // Explicit constructor: it keeps the form without the fields of the period picker (tests, older callers), which
    // send the period as ISO 8601 text.
    @SuppressWarnings("java:S107") // the fields of one form; a parameter object would only repeat them
    public MissionFormInput(final String name, final String description, final String start, final String period,
                            final Boolean published, final String driveThruUrl, final String successCriteria,
                            final String goodSuccessCriteria, final String outstandingSuccessCriteria,
                            final List<String> factions, final String historyEntry,
                            final String imageUrl, final MultipartFile imageFile, final Boolean imageRemove) {
        this(name, description, start, period, published, driveThruUrl, successCriteria, goodSuccessCriteria,
                outstandingSuccessCriteria, factions, historyEntry, null, null, imageUrl, imageFile, imageRemove, null,
                null, null, null);
    }

    /**
     * @return whether the period picker sent at least one of its fields; otherwise the ISO text {@link #period()}
     *         applies.
     */
    public boolean picksPeriod() {
        return periodMonths != null || periodWeeks != null || periodDays != null;
    }

    /**
     * @return whether the user removes the title image.
     */
    public boolean removesImage() {
        return Boolean.TRUE.equals(imageRemove);
    }
}
