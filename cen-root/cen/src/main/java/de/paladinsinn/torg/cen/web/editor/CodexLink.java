/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

/**
 * The input of a Torg Codex link and its check without JavaScript (ADR-065).
 *
 * @param url      the pasted address.
 * @param text     the text of the link.
 * @param markdown the checked Markdown link; {@code null} before the check and for a refused address.
 */
public record CodexLink(String url, String text, String markdown) {
    /** An empty input. */
    static final CodexLink EMPTY = new CodexLink("", "", null);
}
