/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * One row of the history fragment.
 *
 * @param date    the localized creation time.
 * @param type    the translated type.
 * @param creator the creator, or a dash if the reader may not see it (ADR-053).
 * @param data    the text of the entry.
 * @param deleted whether the entry is deleted (only listed on request of ADMIN, JUDGE, and ORGA).
 * @param parts   the text of the entry in parts, some of them with a link.
 */
public record HistoryRow(String date, String type, String creator, String data, boolean deleted, List<Part> parts) {
    /**
     * A part of the text of an entry.
     *
     * @param text the text.
     * @param url  the URL that the text links to; {@code null} for plain text.
     */
    public record Part(String text, String url) {
    }
}
