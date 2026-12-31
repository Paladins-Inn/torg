/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ai;

import de.paladinsinn.torg.cen.application.port.out.ArticleWriterException;
import de.paladinsinn.torg.cen.application.port.out.ArticleWriterPort;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.core.ai.api.AiException;
import de.paladinsinn.torg.core.ai.api.AiRequest;
import de.paladinsinn.torg.core.ai.api.AiTextGenerator;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Map;
import java.util.Objects;

/**
 * Writes and translates the texts of the articles with the AI service of {@code torg-ai} (ADR-071). The instructions come
 * from this class; the data of the use cases goes to the service as data. Without an API key, {@code torg-ai} creates no
 * generator, and the editors see no AI function.
 */
public class AiArticleWriter implements ArticleWriterPort {
    /** The purpose of a formulation, a tag of the metrics. */
    static final String FORMULATE = "cen-formulate";
    /** The purpose of a translation, a tag of the metrics. */
    static final String TRANSLATE = "cen-translate";
    /** The names of the languages in the instructions. */
    private static final Map<String, String> LANGUAGES = Map.of("en", "British English", "de", "German",
            "fr", "French", "es", "Spanish (Spain)");

    /** The instructions of a formulation. */
    static final String FORMULATION = """
            You are an editor of Core Earth News, the news portal of the world of the role-playing game Torg Eternity.
            Write one news article in British English about the event in the data. The article reports the event as
            news inside the game world, for the readers of the faction of the article.

            Rules:
            - Use only the facts of the data. Invent no names, places, numbers, or results.
            - The data names operatives only with placeholders such as {{op1}}. Write a placeholder exactly as given
              wherever you mean that operative. Never write a placeholder in the title.
            - Write no links, no web addresses, no images, and no HTML.
            - title: plain text, at most 120 characters.
            - teaser: one or two sentences of Markdown, at most 500 characters.
            - text: Markdown with short paragraphs, at most 6000 characters.
            - Leave out what the data does not say; do not mention that data is missing.
            """;

    private final ObjectProvider<AiTextGenerator> generator;

    /**
     * @param generator the generator of {@code torg-ai}; missing without an API key.
     */
    public AiArticleWriter(final ObjectProvider<AiTextGenerator> generator) {
        this.generator = Objects.requireNonNull(generator, "generator");
    }

    @Override
    public boolean isAvailable() {
        return generator.getIfAvailable() != null;
    }

    @Override
    public WrittenArticle formulate(final String data) {
        FormulatedArticle article = generate(AiRequest.of(FORMULATE, FORMULATION, data, FormulatedArticle.class));
        return new WrittenArticle(article.title(), article.teaser(), article.text());
    }

    @Override
    public String translate(final ArticleField field, final String from, final String to, final String text) {
        return generate(AiRequest.of(TRANSLATE, translation(field, from, to), text, TranslatedText.class)).text();
    }

    /**
     * @param field the field of the text.
     * @param from  the language code of the text.
     * @param to    the language code of the translation.
     * @return the instructions of a translation.
     */
    static String translation(final ArticleField field, final String from, final String to) {
        String kind = field.markdown() ? "Markdown" : "plain text";
        return """
                You translate a text of Core Earth News, the news portal of the world of the role-playing game Torg
                Eternity, from %s into %s. The text is the %s of a news article, written in %s.

                Rules:
                - Translate the whole text and nothing else; add no comments.
                - Keep every placeholder such as {{op1}} exactly as it is.
                - Keep the Markdown, the addresses of the links, and every image reference such as image:<id> unchanged.
                - Keep the names of persons, factions, cosms, and places.
                - The translation has at most %d characters.
                """.formatted(LANGUAGES.get(from), LANGUAGES.get(to), field.code().replace('-', ' '), kind,
                field.maxLength());
    }

    private <T> T generate(final AiRequest<T> request) {
        AiTextGenerator ai = generator.getIfAvailable();
        if (ai == null) {
            throw new ArticleWriterException("unavailable", null);
        }
        try {
            return ai.generate(request).value();
        } catch (AiException failed) {
            throw new ArticleWriterException(failed.failure().tag(), failed);
        }
    }

    /**
     * The output of a formulation.
     *
     * @param title  the title, plain text.
     * @param teaser the teaser, Markdown.
     * @param text   the text, Markdown.
     */
    public record FormulatedArticle(String title, String teaser, String text) {
    }

    /**
     * The output of a translation.
     *
     * @param text the translation.
     */
    public record TranslatedText(String text) {
    }
}
