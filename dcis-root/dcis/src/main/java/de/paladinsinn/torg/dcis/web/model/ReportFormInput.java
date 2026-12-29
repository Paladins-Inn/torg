/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.springframework.web.multipart.MultipartFile;

/**
 * The submitted fields of the form of a report.
 *
 * @param name         the name.
 * @param factionSlug  no longer used: a new report belongs to the faction selected in the sidebar, and the faction
 *                     of a report never changes (ADR-043). The form does not send it any more.
 * @param note         the id of the note to operatives; blank for none.
 * @param date         the date as the input shows it.
 * @param success      the success state.
 * @param historyEntry the text of the history entry.
 * @param version      the version the user opened; {@code null} or blank for a new report.
 * @param imageUrl     the external URL or the stored URL of the title image; blank for none.
 * @param imageFile    the uploaded title image, if any; it replaces the URL.
 * @param imageRemove  whether the user removes the title image; {@code null} if the check box is missing.
 * @param ced          the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
     * @param ced the Core Earth Date (CED).
 */
public record ReportFormInput(
        String name,
        String factionSlug,
        String note,
        String date,
        String success,
        String historyEntry,
        String version,
        String imageUrl,
        MultipartFile imageFile,
        Boolean imageRemove,
        String ced
) {
    // Explicit constructor: it keeps the form without image fields (tests, older callers) and leaves them empty.
    public ReportFormInput(final String name, final String factionSlug, final String note, final String date,
                           final String success, final String historyEntry, final String version, final String ced) {
        this(name, factionSlug, note, date, success, historyEntry, version, null, null, null, ced);
    }

    /**
     * @return whether the user removes the title image.
     */
    public boolean removesImage() {
        return Boolean.TRUE.equals(imageRemove);
    }
}
