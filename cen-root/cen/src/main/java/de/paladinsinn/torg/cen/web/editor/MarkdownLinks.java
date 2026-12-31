/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.MarkdownLink;

/**
 * Builds the Markdown links of the link pickers (ADR-065).
 */
final class MarkdownLinks {
    private MarkdownLinks() {
    }

    /**
     * @param text the text of the link; blank for the address itself.
     * @param url  the address.
     * @return the Markdown link; characters with a meaning in Markdown are escaped.
     */
    static String link(final String text, final String url) {
        return MarkdownLink.of(text, url);
    }
}
