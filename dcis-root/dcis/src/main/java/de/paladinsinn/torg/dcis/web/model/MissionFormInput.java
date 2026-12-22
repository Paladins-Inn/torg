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
 * @param imageUrl           the external URL or the stored URL of the title image; blank for none.
 * @param imageFile          the uploaded title image, if any; it replaces the URL.
 * @param imageRemove        whether the user removes the title image; {@code null} if the check box is missing.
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
        Integer version,
        String imageUrl,
        MultipartFile imageFile,
        Boolean imageRemove
) {
    // Explicit constructor: it keeps the form without image fields (tests, older callers) and leaves them empty.
    public MissionFormInput(final String name, final String description, final String start, final String period,
                            final Boolean published, final String driveThruUrl, final String successCriteria,
                            final String goodSuccessCriteria, final String outstandingSuccessCriteria,
                            final List<String> factions, final String historyEntry, final Integer version) {
        this(name, description, start, period, published, driveThruUrl, successCriteria, goodSuccessCriteria,
                outstandingSuccessCriteria, factions, historyEntry, version, null, null, null);
    }

    /**
     * @return whether the user removes the title image.
     */
    public boolean removesImage() {
        return Boolean.TRUE.equals(imageRemove);
    }
}
