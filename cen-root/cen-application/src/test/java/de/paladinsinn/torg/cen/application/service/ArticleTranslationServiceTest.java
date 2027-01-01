/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleTranslator;
import de.paladinsinn.torg.cen.application.port.in.AssistRefusedException;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The translation of the empty fields of language versions from the English text. It stores nothing: the result is a
 * proposal for the form of the editor (ADR-071). All data is synthetic.
 */
class ArticleTranslationServiceTest {
    private static final EditorCaller EDITOR = new EditorCaller(new UUID(0, 0xe1), false, Set.of("synthetic-faction"));
    private static final UUID ID = new UUID(0, 0x10);
    private static final ArticleVariant ENGLISH = new ArticleVariant("en", "SYN title", "SYN teaser", "SYN text");

    private final FakeAssistant assistant = new FakeAssistant();
    private final ArticleTranslator translator = new ArticleTranslationService(assistant);

    private static ArticleVariant blank(final String language) {
        return new ArticleVariant(language, "", "", "");
    }

    private static List<ArticleVariant> blankTargets() {
        return List.of(blank("de"), blank("fr"), blank("es"));
    }

    private ArticleTranslator.TranslationRun translate(final List<ArticleVariant> targets) {
        return translator.translate(EDITOR, ID, ENGLISH, targets);
    }

    @Test
    void theEmptyFieldsOfALanguageAreProposedFromTheGivenEnglishText() {
        ArticleTranslator.TranslationRun run = translate(List.of(blank("de")));

        assertThat(run.translated()).containsExactly(
                new ArticleVariant("de", "de:SYN title", "de:SYN teaser", "de:SYN text", "", true));
        assertThat(run.failures()).isEmpty();
        assertThat(run.shortened()).isEmpty();
        assertThat(run.missingConsent()).isEmpty();
        // The English text has no alternative text of the title image, so none is requested.
        assertThat(assistant.requests).containsExactly("title>de", "teaser>de", "text>de");
    }

    @Test
    void existingTextStaysAndIsNotRequested() {
        ArticleTranslator.TranslationRun run = translate(List.of(new ArticleVariant("de", "Mein Titel", "", "  ")));

        assertThat(run.translated()).containsExactly(
                new ArticleVariant("de", "Mein Titel", "de:SYN teaser", "de:SYN text", "", true));
        assertThat(assistant.requests).containsExactly("teaser>de", "text>de");
    }

    @Test
    void englishAndCompleteLanguagesAreLeftAlone() {
        ArticleTranslator.TranslationRun run = translate(List.of(blank("en"),
                new ArticleVariant("de", "a", "b", "c"), blank("fr")));

        assertThat(run.translated()).extracting(ArticleVariant::language).containsExactly("fr");
        assertThat(assistant.requests).containsExactly("title>fr", "teaser>fr", "text>fr");
    }

    @Test
    void aFailedFieldEndsItsLanguageAndKeepsTheRest() {
        assistant.failures.put("teaser>fr", "timeout");

        ArticleTranslator.TranslationRun run = translate(blankTargets());

        assertThat(run.failures()).containsExactly(Map.entry("fr", "timeout"));
        assertThat(run.translated()).extracting(ArticleVariant::language).containsExactly("de", "fr", "es");
        assertThat(run.translated().get(1)).isEqualTo(new ArticleVariant("fr", "fr:SYN title", "", "", "", true));
        assertThat(run.translated().get(2).isComplete()).isTrue();
        assertThat(assistant.requests).doesNotContain("text>fr");
    }

    @Test
    void aRefusedRequestNamesItsLanguageAndProposesNothing() {
        assistant.refusal = new AssistRefusedException(AssistRefusedException.UNAVAILABLE);

        ArticleTranslator.TranslationRun run = translate(List.of(blank("de"), blank("fr")));

        assertThat(run.failures()).containsOnlyKeys("de", "fr").containsEntry("de", "unavailable");
        assertThat(run.translated()).isEmpty();
    }

    @Test
    void aMissingConsentEndsTheWholeRun() {
        SourceRef operative = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 9));
        assistant.refusal = new AssistRefusedException(AssistRefusedException.CONSENT, Set.of(operative));

        ArticleTranslator.TranslationRun run = translate(blankTargets());

        assertThat(run.missingConsent()).containsExactly(operative);
        assertThat(run.failures()).isEmpty();
        assertThat(run.translated()).isEmpty();
        assertThat(assistant.requests).containsExactly("title>de");
    }

    @Test
    void aShortenedTranslationNamesItsLanguage() {
        assistant.shortened.add("text>de");

        assertThat(translate(List.of(blank("de"))).shortened()).containsExactly("de");
    }

    @Test
    void withoutAnEnglishTextOrAnAiServiceNothingIsRequested() {
        assertThat(translator.translate(EDITOR, ID, blank("en"), blankTargets()).translated()).isEmpty();
        assistant.available = false;
        assertThat(translate(blankTargets()).translated()).isEmpty();
        assertThat(assistant.requests).isEmpty();
    }

    /** Translates a text by putting the language before it. */
    private static final class FakeAssistant implements ArticleAssistant {
        private final List<String> requests = new ArrayList<>();
        private final Map<String, String> failures = new HashMap<>();
        private final List<String> shortened = new ArrayList<>();
        private AssistRefusedException refusal;
        private boolean available = true;

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public Optional<FormulationData> formulationData(final EditorCaller caller, final UUID article) {
            return Optional.empty();
        }

        @Override
        public Formulation formulate(final EditorCaller caller, final UUID article) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Translation translate(final EditorCaller caller, final UUID article, final ArticleField field,
                                     final String from, final String text, final List<String> targets) {
            assertThat(from).isEqualTo("en");
            assertThat(targets).hasSize(1);
            String language = targets.getFirst();
            String request = field.code() + ">" + language;
            requests.add(request);
            if (refusal != null) {
                throw refusal;
            }
            if (failures.containsKey(request)) {
                return new Translation(Map.of(), Map.of(language, failures.get(request)), Set.of());
            }
            return new Translation(Map.of(language, language + ":" + text), Map.of(),
                    shortened.contains(request) ? Set.of(language) : Set.of());
        }
    }
}
