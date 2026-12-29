/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import lombok.Builder;

import java.util.List;

/**
 * One row of a history.
 *
 * @param date       the localized time of the entry.
 * @param type       the label of the type, for example the visibility or the kind of the change.
 * @param badge      a second label beside the type; {@code null} for none.
 * @param author     the author; {@code null} if the entry has none or the reader may not see it (ADR-053).
 * @param parts      the text in parts, some of them with a link; empty for no text.
 * @param deleted    whether the entry is deleted.
 * @param changesUrl the URL of the changed values ({@code torg/history/changes.jte}); {@code null} without them.
 */
@Builder
public record HistoryRow(String date, String type, String badge, String author, List<Part> parts, boolean deleted,
                         String changesUrl) {
    /** Copies the parts. */
    public HistoryRow {
        parts = parts == null ? List.of() : List.copyOf(parts);
    }

    /**
     * A part of the text of an entry.
     *
     * @param text the text.
     * @param url  the URL that the text links to; {@code null} for plain text.
     */
    public record Part(String text, String url) {
        /**
         * @param text a text without a link; {@code null} for none.
         * @return the text as the only part, or no part.
         */
        public static List<Part> plain(final String text) {
            return text == null ? List.of() : List.of(new Part(text, null));
        }
    }
}
