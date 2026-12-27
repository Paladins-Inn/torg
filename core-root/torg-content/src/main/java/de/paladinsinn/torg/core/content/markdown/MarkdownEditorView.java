/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.markdown;

import lombok.Builder;

/**
 * The view of the shared Markdown editor {@code torg/markdown/markdownEditor.jte} (ADR-026): a labelled text area with
 * the Markdown source. The script {@code /torg/js/markdown-editor.js} enhances it to an editor with a toolbar; without
 * it the text area works alone. The ids of the parts start with {@link #id()}: {@code <id>-label}, {@code <id>-keys},
 * {@code <id>-help}, and {@code <id>-error}.
 *
 * @param id       the id of the text area.
 * @param name     the name of the text area.
 * @param label    the label.
 * @param note     a short note behind the label, for example that a release needs the field; {@code null} for none.
 * @param value    the Markdown source; {@code null} for none.
 * @param language the language of the source for the attribute {@code lang}; {@code null} for that of the page.
 * @param rows     the rows of the plain text area; default {@value #DEFAULT_ROWS}.
 * @param hint     the hint; {@code null} for none.
 * @param error    the error of the field; {@code null} for none.
 */
@Builder(toBuilder = true)
public record MarkdownEditorView(String id, String name, String label, String note, String value, String language,
                                 Integer rows, String hint, String error) {
    /** The rows of the plain text area. */
    public static final int DEFAULT_ROWS = 14;

    /**
     * Checks the mandatory parts and fills the defaults.
     */
    public MarkdownEditorView {
        if (isBlank(id) || isBlank(name) || isBlank(label)) {
            throw new IllegalArgumentException("A Markdown editor needs an id, a name, and a label.");
        }
        rows = rows == null ? DEFAULT_ROWS : rows;
    }

    private static boolean isBlank(final String value) {
        return value == null || value.isBlank();
    }

    /** @return the ids that describe the text area: its error and its hint; {@code null} for none. */
    public String describedBy() {
        String ids = (error == null ? "" : id + "-error ") + (hint == null ? "" : id + "-help");
        return ids.isBlank() ? null : ids.strip();
    }
}
