/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

/**
 * Builds a Markdown link whose text can come from a user (ADR-065, ADR-071): the link pickers of the editors and the
 * operatives that an AI answer names share it.
 */
public final class MarkdownLink {
    private MarkdownLink() {
    }

    /**
     * @param text the text of the link; blank for the address itself.
     * @param url  the address.
     * @return the Markdown link; line breaks become spaces, and characters with a meaning in Markdown are escaped.
     */
    public static String of(final String text, final String url) {
        String label = text == null || text.isBlank() ? url : text;
        return "[" + label.strip().replaceAll("\\s+", " ").replaceAll("([\\\\\\[\\]])", "\\\\$1") + "]("
                + url.strip().replace("(", "%28").replace(")", "%29") + ")";
    }
}
