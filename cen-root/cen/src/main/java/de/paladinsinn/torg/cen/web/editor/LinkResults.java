/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import java.util.List;

/**
 * The matches of the DCIS link picker (ADR-065), the model of the fragment {@code cen/fragments/linkResults.jte}.
 *
 * @param count   the number of matches as text, which the page announces.
 * @param options the matches.
 */
public record LinkResults(String count, List<Option> options) {
    /**
     * Copies the matches.
     */
    public LinkResults {
        options = List.copyOf(options);
    }

    /**
     * A match.
     *
     * @param kind     the kind of the object in the language of the page.
     * @param name     the name.
     * @param insert   the accessible name of the button that inserts the link.
     * @param markdown the Markdown link.
     */
    public record Option(String kind, String name, String insert, String markdown) {
    }
}
