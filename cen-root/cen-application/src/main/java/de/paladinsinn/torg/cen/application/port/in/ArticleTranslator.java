/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port of the translation of an article with the AI service (ADR-071): it fills the empty fields of language
 * versions from the English text. Like {@link ArticleAssistant}, it stores nothing: every result is a proposal for the
 * unsaved form of the editor, and its name has no suffix of a use case transaction, so no database transaction is open
 * while the AI service works (ADR-049).
 */
public interface ArticleTranslator {
    /**
     * Translates into one language after the other. A language keeps the fields that were translated before a field
     * failed. A missing consent ends the run, because it refuses every language. Without an AI service or an English
     * text, nothing happens.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param english the English text, also an unsaved one.
     * @param targets the language versions as the form of the editor holds them; an English one is left alone.
     * @return what is proposed.
     * @throws ArticleNotFoundException if the article is missing or outside the scope of the editor.
     */
    TranslationRun translate(EditorCaller caller, UUID article, ArticleVariant english, List<ArticleVariant> targets);

    /**
     * The result of a run.
     *
     * @param translated     the targets that got a text, with the proposed texts in their empty fields and marked as AI
     *                       output.
     * @param failures       the reasons of the failed languages by language code.
     * @param missingConsent the operatives whose handlers have to consent to the AI processing.
     * @param shortened      the languages with a translation that was cut to the longest length of its field.
     */
    record TranslationRun(List<ArticleVariant> translated, Map<String, String> failures,
                          Set<SourceRef> missingConsent, Set<String> shortened) {
        /** Copies the collections. */
        public TranslationRun {
            translated = List.copyOf(translated);
            failures = Map.copyOf(failures);
            missingConsent = Set.copyOf(missingConsent);
            shortened = Set.copyOf(shortened);
        }
    }
}
