/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port of the AI assistance of the editors (ADR-071). Its name has no suffix of a use case transaction, so no
 * database transaction is open while the AI service works (ADR-049). It stores nothing: every result is a proposal for
 * the unsaved form of the editor. The commands throw {@link ArticleNotFoundException} for an article outside the scope of
 * the editor and {@link AssistRefusedException} if the request is refused or fails.
 */
public interface ArticleAssistant {
    /**
     * @return whether the AI service is configured; without it, the editors see no AI function.
     */
    boolean isAvailable();

    /**
     * What a formulation would send to the AI service, so the editor sees it beforehand.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @return the data; empty if the article is missing, outside the scope of the editor, or has no source.
     */
    Optional<FormulationData> formulationData(EditorCaller caller, UUID article);

    /**
     * Writes an English variant from the source object of the article.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @return the proposal.
     */
    Formulation formulate(EditorCaller caller, UUID article);

    /**
     * Translates the text of one field into other languages, one request per language. A failed language leaves the
     * others.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param field   the field.
     * @param from    the language code of the text.
     * @param text    the text, also an unsaved one.
     * @param targets the language codes of the translations; the language of the text and unknown codes are left out.
     * @return the translations and the failures.
     */
    Translation translate(EditorCaller caller, UUID article, ArticleField field, String from, String text,
                          List<String> targets);

    /**
     * The data of a formulation.
     *
     * @param text    the data as the AI service gets it.
     * @param omitted the number of team members left out, because their handlers did not consent to the AI processing.
     */
    record FormulationData(String text, int omitted) {
    }

    /**
     * A proposed English variant.
     *
     * @param variant   the variant with the flag of AI output; it has no alternative text of the title image.
     * @param shortened whether a text was cut to its longest length.
     */
    record Formulation(ArticleVariant variant, boolean shortened) {
    }

    /**
     * Proposed translations of one field.
     *
     * @param texts     the translations by language code.
     * @param failures  the reasons of the failed languages by language code.
     * @param shortened the languages whose translation was cut to the longest length.
     */
    record Translation(Map<String, String> texts, Map<String, String> failures, Set<String> shortened) {
        /** Copies the maps. */
        public Translation {
            texts = Map.copyOf(texts);
            failures = Map.copyOf(failures);
            shortened = Set.copyOf(shortened);
        }
    }
}
