/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceObject;

import java.util.List;

/**
 * An article with its source object for the editor (ADR-065). The source object holds only publishable fields; it is
 * visible to editors only.
 *
 * @param article the article.
 * @param source  the source copy, or {@code null} if it is gone.
 * @param dcisUrl the URL of the source object in the DCIS.
 * @param team    the members of the team of a debrief or report with the names of their operatives; empty otherwise.
 */
public record EditorArticleView(Article article, SourceObject source, String dcisUrl, List<TeamEntry> team) {
    /**
     * Copies the team.
     */
    public EditorArticleView {
        team = team == null ? List.of() : List.copyOf(team);
    }

    /**
     * An article without team members.
     *
     * @param article the article.
     * @param source  the source copy, or {@code null}.
     * @param dcisUrl the URL of the source object in the DCIS.
     */
    public EditorArticleView(final Article article, final SourceObject source, final String dcisUrl) {
        this(article, source, dcisUrl, List.of());
    }

    /**
     * A member of the team of the source object. Only operatives whose handlers consent to the naming are members
     * (ADR-041).
     *
     * @param name        the name of the operative, or {@code null} if its copy is missing.
     * @param dcisUrl     the page of the operative in the DCIS.
     * @param outcome     the personal outcome, or {@code null}.
     * @param description the personal debrief, or {@code null}.
     * @param aiConsent   whether the consent of the handler covers the AI processing (ADR-071).
     */
    public record TeamEntry(String name, String dcisUrl, String outcome, String description, boolean aiConsent) {
    }
}
