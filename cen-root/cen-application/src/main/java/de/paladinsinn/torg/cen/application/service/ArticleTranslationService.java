/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleTranslator;
import de.paladinsinn.torg.cen.application.port.in.AssistRefusedException;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Proposes translations of the English text for the empty fields of language versions (ADR-071). It reads and stores no
 * article: the editor decides about each proposal and saves it.
 */
public class ArticleTranslationService implements ArticleTranslator {
    private final ArticleAssistant assistant;

    /**
     * @param assistant the AI assistance.
     */
    public ArticleTranslationService(final ArticleAssistant assistant) {
        this.assistant = Objects.requireNonNull(assistant, "assistant");
    }

    @Override
    public TranslationRun translate(final EditorCaller caller, final UUID article, final ArticleVariant english,
                                    final List<ArticleVariant> targets) {
        List<ArticleVariant> translated = new ArrayList<>();
        Map<String, String> failures = new LinkedHashMap<>();
        Set<SourceRef> missingConsent = new LinkedHashSet<>();
        Set<String> shortened = new LinkedHashSet<>();
        if (!assistant.isAvailable()) {
            return new TranslationRun(translated, failures, missingConsent, shortened);
        }
        for (ArticleVariant target : targets) {
            String code = target.language();
            if (ArticleLanguage.DEFAULT.equals(code)) {
                continue;
            }
            ArticleVariant translation = new ArticleVariant(code, "", "", "");
            try {
                for (ArticleField field : emptyFields(english, target)) {
                    ArticleAssistant.Translation answer = assistant.translate(caller, article, field,
                            ArticleLanguage.DEFAULT, english.field(field), List.of(code));
                    if (answer.failures().containsKey(code)) {
                        failures.put(code, answer.failures().get(code));
                        break;
                    }
                    translation = translation.withField(field, answer.texts().getOrDefault(code, ""));
                    if (answer.shortened().contains(code)) {
                        shortened.add(code);
                    }
                }
            } catch (AssistRefusedException refused) {
                if (refused.getOperatives().isEmpty()) {
                    failures.put(code, refused.getReason());
                } else {
                    missingConsent.addAll(refused.getOperatives());
                }
            }
            ArticleVariant filled = target.filledWith(translation);
            if (!filled.equals(target)) {
                translated.add(filled.withAiAssisted(true));
            }
            if (!missingConsent.isEmpty()) {
                break;
            }
        }
        return new TranslationRun(translated, failures, missingConsent, shortened);
    }

    /** The fields to translate: English has a text, the target has none. */
    private static List<ArticleField> emptyFields(final ArticleVariant english, final ArticleVariant target) {
        return Arrays.stream(ArticleField.values())
                .filter(field -> !english.field(field).isBlank() && target.field(field).isBlank())
                .toList();
    }
}
