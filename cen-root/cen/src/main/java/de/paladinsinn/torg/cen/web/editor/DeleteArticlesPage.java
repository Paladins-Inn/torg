/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import java.util.List;
import java.util.Map;

/**
 * The model of the question before the deletion of articles {@code cen/pages/editorDelete.jte} (ADR-065).
 *
 * @param frame      the page frame.
 * @param action     the address that deletes the articles.
 * @param parameters the parameters of the work list, which the answer leads back to.
 * @param cancelUrl  the work list.
 * @param published  the warning about published articles, or {@code null} without one.
 * @param missing    the note about selected articles that are gone, or {@code null}.
 * @param entries    the articles.
 */
public record DeleteArticlesPage(EditorFrame frame, String action, Map<String, String> parameters, String cancelUrl,
                                 String published, String missing, List<Entry> entries) {
    /**
     * Copies the list.
     */
    public DeleteArticlesPage {
        entries = List.copyOf(entries);
    }

    /**
     * An article.
     *
     * @param value  the id with the shown state and notice; see {@link SelectedArticle}.
     * @param title  the title, or a text for an article without title.
     * @param kind   the kind of the source object.
     * @param state  the state.
     * @param notice the notice about the source object, or {@code null}.
     */
    public record Entry(String value, String title, String kind, String state, String notice) {
    }
}
